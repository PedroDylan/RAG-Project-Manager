package com.mendes15.gestor_de_projetos_com_retrieval_augmented_generation.rag;

import com.mendes15.gestor_de_projetos_com_retrieval_augmented_generation.model.DocumentoFonte;
import com.mendes15.gestor_de_projetos_com_retrieval_augmented_generation.model.DocumentoTrecho;
import com.mendes15.gestor_de_projetos_com_retrieval_augmented_generation.model.Projeto;
import com.mendes15.gestor_de_projetos_com_retrieval_augmented_generation.model.Tarefa;
import com.mendes15.gestor_de_projetos_com_retrieval_augmented_generation.model.Usuario;
import com.mendes15.gestor_de_projetos_com_retrieval_augmented_generation.repository.DocumentoFonteRepository;
import com.mendes15.gestor_de_projetos_com_retrieval_augmented_generation.repository.DocumentoTrechoRepository;
import com.mendes15.gestor_de_projetos_com_retrieval_augmented_generation.repository.ProjetoRepository;
import com.mendes15.gestor_de_projetos_com_retrieval_augmented_generation.repository.TarefaRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Mantém no índice vetorial o conteúdo do projeto e de suas tarefas (título, descrição, requisitos,
 * responsável, coluna, dependências e comentários), além dos documentos enviados. Só refaz embeddings
 * do que mudou (comparando um hash do texto) e remove do índice o que deixou de existir.
 */
@Service
public class KnowledgeIndexer {
    private static final Logger log = LoggerFactory.getLogger(KnowledgeIndexer.class);

    public record Resultado(boolean executado, int indexados, int removidos, int inalterados, String mensagem) {}

    private record Item(String origem, Long recursoId, String titulo, String texto, String hash) {
        String key() { return origem + ":" + recursoId; }
    }

    private record Prepared(Item item, List<String> chunks, int firstVector) {}

    private final ProjetoRepository projetos;
    private final TarefaRepository tarefas;
    private final DocumentoFonteRepository documentos;
    private final DocumentoTrechoRepository trechos;
    private final KnowledgeViews views;
    private final EmbeddingProvider embeddings;
    private final VectorIndex index;
    private final RagProperties properties;
    private final TransactionTemplate readTx;
    private final TransactionTemplate writeTx;
    private final Map<Long, ReentrantLock> locks = new ConcurrentHashMap<>();

    public KnowledgeIndexer(ProjetoRepository projetos, TarefaRepository tarefas, DocumentoFonteRepository documentos,
                            DocumentoTrechoRepository trechos, KnowledgeViews views, EmbeddingProvider embeddings,
                            VectorIndex index, RagProperties properties, PlatformTransactionManager transactionManager) {
        this.projetos = projetos;
        this.tarefas = tarefas;
        this.documentos = documentos;
        this.trechos = trechos;
        this.views = views;
        this.embeddings = embeddings;
        this.index = index;
        this.properties = properties;
        // REQUIRES_NEW: a sincronização pode ser disparada dentro de uma consulta somente leitura.
        this.readTx = new TransactionTemplate(transactionManager);
        this.readTx.setReadOnly(true);
        this.readTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.writeTx = new TransactionTemplate(transactionManager);
        this.writeTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    private boolean active() {
        return properties.isEnabled() && !properties.getApiKey().isBlank();
    }

    /** Sincroniza ao consultar: nunca lança exceção, pois a consulta deve funcionar mesmo sem a indexação. */
    public void syncQuietly(Long projetoId) {
        if (!properties.isAutoSync() || !active()) return;
        try {
            sync(projetoId);
        } catch (RuntimeException ex) {
            log.warn("Sincronização do índice do projeto {} falhou ({}).", projetoId, ex.getClass().getSimpleName());
        }
    }

    /** Apaga o índice automático do projeto e o recria do zero. */
    public Resultado reindex(Long projetoId) {
        if (!active()) return new Resultado(false, 0, 0, 0, "IA desabilitada: configure RAG_ENABLED e GEMINI_API_KEY.");
        writeTx.executeWithoutResult(status ->
                documentos.deleteAll(documentos.listarIndicesAutomaticos(projetoId)));
        return sync(projetoId);
    }

    public Resultado sync(Long projetoId) {
        if (!active()) return new Resultado(false, 0, 0, 0, "IA desabilitada: configure RAG_ENABLED e GEMINI_API_KEY.");
        ReentrantLock lock = locks.computeIfAbsent(projetoId, id -> new ReentrantLock());
        if (!lock.tryLock()) return new Resultado(false, 0, 0, 0, "Indexação já em andamento.");
        try {
            embeddings.prepare();
            String model = embeddings.fingerprint();
            List<Item> desired = readTx.execute(status -> collect(projetoId));
            if (desired == null) return new Resultado(false, 0, 0, 0, "Projeto arquivado ou inexistente.");
            List<SyncPlanner.Existing> existing = readTx.execute(status -> documentos.listarIndicesAutomaticos(projetoId)
                    .stream().map(d -> new SyncPlanner.Existing(d.getOrigem() + ":" + d.getRecursoId(), d.getId(),
                            d.getHashConteudo(), d.getEmbeddingModel())).toList());
            SyncPlanner.Plan plan = SyncPlanner.plan(
                    desired.stream().map(i -> new SyncPlanner.Wanted(i.key(), i.hash())).toList(),
                    existing == null ? List.of() : existing, model);

            int indexed = 0;
            if (!plan.toIndex().isEmpty()) {
                List<Item> stale = desired.stream().filter(i -> plan.toIndex().contains(i.key())).toList();
                indexed = embedAndStore(projetoId, stale, plan.obsoleteDocIds(), model);
            } else if (!plan.obsoleteDocIds().isEmpty()) {
                deleteDocuments(plan.obsoleteDocIds());
            }
            int refreshed = refreshDocuments(projetoId, model);
            return new Resultado(true, indexed + refreshed, plan.obsoleteDocIds().size(), plan.unchanged(), "Índice atualizado.");
        } catch (AiUnavailableException ex) {
            log.warn("Indexação do projeto {} adiada: {}", projetoId, ex.getReason());
            return new Resultado(false, 0, 0, 0, "Provedor de IA indisponível; tente novamente em instantes.");
        } finally {
            lock.unlock();
        }
    }

    private List<Item> collect(Long projetoId) {
        Projeto project = projetos.findById(projetoId).orElse(null);
        if (project == null || project.isArquivado()) return null;
        List<Tarefa> all = tarefas.findByProjetoId(projetoId);
        List<Item> items = new ArrayList<>();
        String projectText = KnowledgeText.project(new KnowledgeText.ProjectView(project.getId(), project.getNome(),
                project.getDescricao(), project.isArquivado(),
                project.getGerente() == null ? null : project.getGerente().getDisplayName(),
                project.getEquipe().stream().map(Usuario::getDisplayName).toList(), all.size()));
        items.add(item("PROJETO", project.getId(), project.getNome(), projectText));
        for (Tarefa task : all) {
            items.add(item("TAREFA", task.getId(), task.getTitulo(), KnowledgeText.task(views.of(task, true), null)));
        }
        return items;
    }

    private Item item(String origem, Long id, String titulo, String texto) {
        return new Item(origem, id, titulo, texto, sha256(texto));
    }

    private int embedAndStore(Long projetoId, List<Item> stale, List<Long> obsolete, String model) {
        List<Prepared> prepared = new ArrayList<>();
        List<String> texts = new ArrayList<>();
        for (Item item : stale) {
            List<String> chunks = TextChunker.split(item.texto(), properties.getChunkSize(), properties.getOverlap());
            prepared.add(new Prepared(item, chunks, texts.size()));
            for (String chunk : chunks) texts.add(item.titulo() + "\n" + chunk);
        }
        List<double[]> vectors = embeddings.embed(texts, false);
        if (vectors.size() != texts.size()) throw new AiUnavailableException("Embeddings incompletos.");
        deleteDocuments(obsolete);
        int stored = 0;
        for (Prepared entry : prepared) {
            try {
                writeTx.executeWithoutResult(status -> store(projetoId, entry, vectors, model));
                stored++;
            } catch (DataAccessException ex) {
                log.warn("Falha ao gravar o índice de {} ({}).", entry.item().key(), ex.getClass().getSimpleName());
            }
        }
        return stored;
    }

    private void store(Long projetoId, Prepared entry, List<double[]> vectors, String model) {
        DocumentoFonte document = new DocumentoFonte();
        document.setProjeto(projetos.getReferenceById(projetoId));
        document.setNome(entry.item().titulo());
        document.setTipo(entry.item().origem().toLowerCase());
        document.setOrigem(entry.item().origem());
        document.setRecursoId(entry.item().recursoId());
        document.setHashConteudo(entry.item().hash());
        document.setStatusIndexacao("INDEXADO");
        document.setEmbeddingModel(model);
        document.setQuantidadeTrechos(entry.chunks().size());
        documentos.saveAndFlush(document);
        for (int i = 0; i < entry.chunks().size(); i++) {
            DocumentoTrecho chunk = new DocumentoTrecho();
            chunk.setDocumento(document);
            chunk.setOrdem(i);
            chunk.setTexto(entry.chunks().get(i));
            trechos.saveAndFlush(chunk);
            index.put(chunk.getId(), vectors.get(entry.firstVector() + i), model);
        }
    }

    private void deleteDocuments(List<Long> ids) {
        if (ids.isEmpty()) return;
        try {
            writeTx.executeWithoutResult(status -> documentos.deleteAllById(ids));
        } catch (DataAccessException ex) {
            log.warn("Falha ao remover itens obsoletos do índice ({}).", ex.getClass().getSimpleName());
        }
    }

    /** Reaplica embeddings em documentos enviados quando o modelo de embeddings mudou. */
    private int refreshDocuments(Long projetoId, String model) {
        List<Long> ids = readTx.execute(status -> documentos.listarDocumentosComOutroModelo(projetoId, model)
                .stream().map(DocumentoFonte::getId).toList());
        if (ids == null || ids.isEmpty()) return 0;
        int refreshed = 0;
        for (Long id : ids) {
            record Loaded(String name, List<Long> chunkIds, List<String> texts) {}
            Loaded loaded = readTx.execute(status -> {
                DocumentoFonte document = documentos.findById(id).orElse(null);
                if (document == null) return null;
                List<DocumentoTrecho> list = trechos.findByDocumentoIdOrderByOrdem(id);
                return new Loaded(document.getNome(), list.stream().map(DocumentoTrecho::getId).toList(),
                        list.stream().map(t -> "Documento: " + document.getNome() + "\n" + t.getTexto()).toList());
            });
            if (loaded == null || loaded.texts().isEmpty()) continue;
            List<double[]> vectors = embeddings.embed(loaded.texts(), false);
            if (vectors.size() != loaded.texts().size()) throw new AiUnavailableException("Embeddings incompletos.");
            try {
                writeTx.executeWithoutResult(status -> {
                    for (int i = 0; i < vectors.size(); i++) index.put(loaded.chunkIds().get(i), vectors.get(i), model);
                    documentos.findById(id).ifPresent(d -> { d.setEmbeddingModel(model); documentos.save(d); });
                });
                refreshed++;
            } catch (DataAccessException ex) {
                log.warn("Falha ao reindexar o documento {} ({}).", id, ex.getClass().getSimpleName());
            }
        }
        return refreshed;
    }

    static String sha256(String text) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}

package com.mendes15.gestor_de_projetos_com_retrieval_augmented_generation.rag;

import com.mendes15.gestor_de_projetos_com_retrieval_augmented_generation.model.Projeto;
import com.mendes15.gestor_de_projetos_com_retrieval_augmented_generation.repository.DocumentoFonteRepository;
import com.mendes15.gestor_de_projetos_com_retrieval_augmented_generation.security.AccessPolicy;
import com.mendes15.gestor_de_projetos_com_retrieval_augmented_generation.service.ProjetoService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static com.mendes15.gestor_de_projetos_com_retrieval_augmented_generation.rag.RagDtos.*;

/** Diagnóstico da IA para a interface: diz o que falta configurar em vez de apenas falhar. */
@Service @RequiredArgsConstructor @Transactional(readOnly=true)
public class AiStatusService {
    private final ProjetoService projetos;
    private final AccessPolicy access;
    private final DocumentoFonteRepository documentos;
    private final RagProperties properties;
    private final GeminiGateway gateway;
    private final VectorIndex index;
    private final EmbeddingProvider embeddings;

    /** {@code testar} faz uma chamada real de embedding para validar chave, modelo e cota. */
    public Status status(Long projetoId, boolean testar) {
        Projeto project = projetos.findById(projetoId);
        access.requireView(project);
        boolean key = !properties.getApiKey().isBlank();
        int tasks = (int) documentos.listarIndicesAutomaticos(projetoId).stream().filter(d -> "TAREFA".equals(d.getOrigem())).count();
        int docs = documentos.listarDocumentos(projetoId).size();
        boolean providerOk = false;
        String message;
        if (!properties.isEnabled()) message = "IA desabilitada: defina RAG_ENABLED=true.";
        else if (!key) message = "Chave ausente: defina GEMINI_API_KEY.";
        else {
            if (testar) {
                try {
                    embeddings.prepare();
                    embeddings.embed(java.util.List.of("teste de conexão"), true);
                    providerOk = true;
                } catch (AiUnavailableException ex) { providerOk = false; }
            }
            if (testar && !providerOk) message = "A chave está configurada, mas o provedor não respondeu. Veja o último erro.";
            else if (!index.available()) message = "Índice vetorial (pgvector) indisponível; usando busca por palavras-chave.";
            else message = testar ? "IA operacional." : "IA configurada.";
        }
        return new Status(properties.isEnabled(), key, index.available(), gateway.chatModelName(),
                gateway.embeddingModelName(), tasks, docs, providerOk, message, gateway.lastError());
    }
}

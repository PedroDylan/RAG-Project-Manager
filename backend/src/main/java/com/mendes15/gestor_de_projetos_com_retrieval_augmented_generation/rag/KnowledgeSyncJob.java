package com.mendes15.gestor_de_projetos_com_retrieval_augmented_generation.rag;

import com.mendes15.gestor_de_projetos_com_retrieval_augmented_generation.model.Projeto;
import com.mendes15.gestor_de_projetos_com_retrieval_augmented_generation.repository.ProjetoRepository;
import java.util.List;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Mantém o índice dos projetos ativos atualizado mesmo sem consultas (tarefas editadas, comentários novos). */
@Component
public class KnowledgeSyncJob {
    private final ProjetoRepository projetos;
    private final KnowledgeIndexer indexer;
    private final RagProperties properties;

    public KnowledgeSyncJob(ProjetoRepository projetos, KnowledgeIndexer indexer, RagProperties properties) {
        this.projetos = projetos;
        this.indexer = indexer;
        this.properties = properties;
    }

    @Scheduled(fixedDelayString = "${rag.sync-interval-ms:600000}", initialDelayString = "${rag.sync-initial-delay-ms:30000}")
    public void run() {
        if (!properties.isEnabled() || !properties.isAutoSync() || properties.getApiKey().isBlank()) return;
        List<Long> ids = projetos.findAll().stream().filter(p -> !p.isArquivado()).map(Projeto::getId).toList();
        for (Long id : ids) indexer.syncQuietly(id);
    }
}

package com.mendes15.gestor_de_projetos_com_retrieval_augmented_generation.repository;

import com.mendes15.gestor_de_projetos_com_retrieval_augmented_generation.model.DocumentoFonte;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface DocumentoFonteRepository extends JpaRepository<DocumentoFonte, Long> {
    List<DocumentoFonte> findByProjetoIdOrderByIdDesc(Long projetoId);

    /** Documentos enviados manualmente (exclui os índices automáticos de projetos e tarefas). */
    @Query("select d from DocumentoFonte d where d.projeto.id = :projetoId and (d.origem is null or d.origem = 'DOCUMENTO') order by d.id desc")
    List<DocumentoFonte> listarDocumentos(Long projetoId);

    /** Índices automáticos (projeto e tarefas) mantidos pelo indexador. */
    @Query("select d from DocumentoFonte d where d.projeto.id = :projetoId and d.origem in ('PROJETO', 'TAREFA')")
    List<DocumentoFonte> listarIndicesAutomaticos(Long projetoId);

    @Query("select d from DocumentoFonte d where d.projeto.id = :projetoId and (d.origem is null or d.origem = 'DOCUMENTO') and d.embeddingModel <> :modelo")
    List<DocumentoFonte> listarDocumentosComOutroModelo(Long projetoId, String modelo);
}

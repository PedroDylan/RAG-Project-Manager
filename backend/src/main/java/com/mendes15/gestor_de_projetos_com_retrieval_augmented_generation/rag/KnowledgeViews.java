package com.mendes15.gestor_de_projetos_com_retrieval_augmented_generation.rag;

import com.mendes15.gestor_de_projetos_com_retrieval_augmented_generation.model.ComentarioTarefa;
import com.mendes15.gestor_de_projetos_com_retrieval_augmented_generation.model.DependenciaTarefa;
import com.mendes15.gestor_de_projetos_com_retrieval_augmented_generation.model.Tarefa;
import com.mendes15.gestor_de_projetos_com_retrieval_augmented_generation.model.Usuario;
import com.mendes15.gestor_de_projetos_com_retrieval_augmented_generation.repository.ComentarioTarefaRepository;
import com.mendes15.gestor_de_projetos_com_retrieval_augmented_generation.repository.DependenciaTarefaRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/** Converte entidades em {@link KnowledgeText.TaskView}. Use dentro de uma transação ou sessão aberta. */
@Component
public class KnowledgeViews {
    private final ComentarioTarefaRepository comentarios;
    private final DependenciaTarefaRepository dependencias;

    public KnowledgeViews(ComentarioTarefaRepository comentarios, DependenciaTarefaRepository dependencias) {
        this.comentarios = comentarios;
        this.dependencias = dependencias;
    }

    /** {@code full} inclui comentários e dependências (uma consulta a mais por tarefa cada). */
    public KnowledgeText.TaskView of(Tarefa task, boolean full) {
        Usuario owner = task.getResponsavel();
        List<String> comments = new ArrayList<>();
        List<String> prerequisites = new ArrayList<>();
        if (full) {
            for (ComentarioTarefa comment : comentarios.findByTarefaIdOrderByIdAsc(task.getId())) {
                String author = comment.getAutor() == null ? "Alguém" : comment.getAutor().getDisplayName();
                comments.add(author + ": " + comment.getTexto());
            }
            if (comments.size() > 5) comments = new ArrayList<>(comments.subList(comments.size() - 5, comments.size()));
            for (DependenciaTarefa dependency : dependencias.listarPrerequisitos(task.getId())) {
                prerequisites.add("T" + dependency.getPrerequisito().getId() + " (" + dependency.getPrerequisito().getTitulo() + ")");
            }
        }
        Instant updated = task.getUpdatedAt() == null ? null : Instant.ofEpochMilli(task.getUpdatedAt().getTime());
        return new KnowledgeText.TaskView(task.getId(), task.getTitulo(), String.valueOf(task.getStatus()),
                String.valueOf(task.getPrioridade()), task.getComplexidade(), task.getPrazo(),
                owner == null ? null : owner.getDisplayName(), owner == null ? null : owner.getId(),
                task.getColuna() == null ? null : task.getColuna().getNome(), task.getTecnologias(),
                task.getConteudo(), task.getRequisitos(), prerequisites, comments, updated);
    }
}

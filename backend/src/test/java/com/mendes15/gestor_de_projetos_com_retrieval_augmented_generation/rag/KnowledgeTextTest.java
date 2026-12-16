package com.mendes15.gestor_de_projetos_com_retrieval_augmented_generation.rag;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class KnowledgeTextTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 7);

    private KnowledgeText.TaskView task(String status, LocalDate deadline, String owner) {
        return new KnowledgeText.TaskView(12, "Criar API de agendamentos", status, "ALTA", 4, deadline, owner,
                owner == null ? null : 3L, "Em revisão", Set.of("Java"), "Endpoints REST de agenda", "Spring Boot",
                List.of("T10 (Modelar o banco)"), List.of("Bruno: falta validar os horários"), null);
    }

    @Test void describesTaskWithOwnerColumnDependenciesAndComments() {
        String text = KnowledgeText.task(task("EM_ANDAMENTO", LocalDate.of(2026, 12, 20), "Bruno"), TODAY);
        assertTrue(text.contains("Tarefa 12: Criar API de agendamentos."));
        assertTrue(text.contains("Responsável: Bruno (ID 3)"));
        assertTrue(text.contains("Coluna do quadro: Em revisão"));
        assertTrue(text.contains("Depende de: T10 (Modelar o banco)"));
        assertTrue(text.contains("Comentários recentes: Bruno: falta validar os horários"));
        assertFalse(text.contains("ATRASADA"));
    }

    @Test void flagsOverdueOnlyForOpenTasks() {
        assertTrue(KnowledgeText.task(task("PENDENTE", LocalDate.of(2026, 12, 4), null), TODAY)
                .contains("ATRASADA há 3 dia(s)"));
        assertFalse(KnowledgeText.task(task("CONCLUIDA", LocalDate.of(2026, 12, 4), null), TODAY)
                .contains("ATRASADA"));
    }

    @Test void marksUnassignedTasks() {
        assertTrue(KnowledgeText.task(task("PENDENTE", null, null), TODAY).contains("sem responsável"));
    }

    @Test void describesProjectWithTeam() {
        String text = KnowledgeText.project(new KnowledgeText.ProjectView(1, "Aurora", "Agenda online", false,
                "Ana", List.of("Ana", "Bruno"), 5));
        assertTrue(text.contains("Gerente: Ana"));
        assertTrue(text.contains("Equipe: Ana, Bruno"));
        assertEquals(true, text.contains("Total de tarefas: 5"));
    }
}

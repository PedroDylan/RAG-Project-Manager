package com.mendes15.gestor_de_projetos_com_retrieval_augmented_generation.rag;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class SyncPlannerTest {
    private static final String MODEL = "gemini-embedding-001:768";

    @Test void indexesNewItemsAndSkipsUnchangedOnes() {
        var plan = SyncPlanner.plan(
                List.of(new SyncPlanner.Wanted("TAREFA:1", "a"), new SyncPlanner.Wanted("TAREFA:2", "b")),
                List.of(new SyncPlanner.Existing("TAREFA:1", 10L, "a", MODEL)), MODEL);
        assertEquals(List.of("TAREFA:2"), plan.toIndex());
        assertEquals(1, plan.unchanged());
        assertTrue(plan.obsoleteDocIds().isEmpty());
    }

    @Test void replacesChangedContentAndOtherEmbeddingModel() {
        var plan = SyncPlanner.plan(
                List.of(new SyncPlanner.Wanted("TAREFA:1", "novo"), new SyncPlanner.Wanted("TAREFA:2", "b")),
                List.of(new SyncPlanner.Existing("TAREFA:1", 10L, "antigo", MODEL),
                        new SyncPlanner.Existing("TAREFA:2", 11L, "b", "outro-modelo:768")), MODEL);
        assertEquals(List.of("TAREFA:1", "TAREFA:2"), plan.toIndex());
        assertEquals(List.of(10L, 11L), plan.obsoleteDocIds());
        assertEquals(0, plan.unchanged());
    }

    @Test void removesOrphansAndDuplicates() {
        var plan = SyncPlanner.plan(
                List.of(new SyncPlanner.Wanted("TAREFA:1", "a")),
                List.of(new SyncPlanner.Existing("TAREFA:1", 10L, "a", MODEL),
                        new SyncPlanner.Existing("TAREFA:1", 12L, "a", MODEL),
                        new SyncPlanner.Existing("TAREFA:9", 13L, "z", MODEL)), MODEL);
        assertTrue(plan.toIndex().isEmpty());
        assertEquals(List.of(12L, 13L), plan.obsoleteDocIds());
        assertEquals(1, plan.unchanged());
    }
}

package com.mendes15.gestor_de_projetos_com_retrieval_augmented_generation.rag;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Decide o que reindexar e o que remover, comparando o conteúdo atual com o que já está indexado. */
public final class SyncPlanner {
    public record Wanted(String key, String hash) {}

    public record Existing(String key, Long docId, String hash, String model) {}

    /** {@code toIndex}: chaves a (re)indexar. {@code obsoleteDocIds}: documentos a excluir (substituídos, órfãos ou duplicados). */
    public record Plan(List<String> toIndex, List<Long> obsoleteDocIds, int unchanged) {}

    private SyncPlanner() {}

    public static Plan plan(List<Wanted> wanted, List<Existing> existing, String model) {
        Map<String, Existing> current = new HashMap<>();
        List<Long> obsolete = new ArrayList<>();
        for (Existing item : existing) {
            // Duplicatas da mesma chave (por concorrência) são descartadas.
            if (current.putIfAbsent(item.key(), item) != null) obsolete.add(item.docId());
        }
        List<String> toIndex = new ArrayList<>();
        Set<String> wantedKeys = new HashSet<>();
        int unchanged = 0;
        for (Wanted item : wanted) {
            wantedKeys.add(item.key());
            Existing found = current.get(item.key());
            if (found == null) {
                toIndex.add(item.key());
            } else if (!item.hash().equals(found.hash()) || !model.equals(found.model())) {
                toIndex.add(item.key());
                obsolete.add(found.docId());
            } else {
                unchanged++;
            }
        }
        for (Existing item : current.values()) {
            if (!wantedKeys.contains(item.key())) obsolete.add(item.docId());
        }
        return new Plan(toIndex, obsolete, unchanged);
    }
}

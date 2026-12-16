package com.mendes15.gestor_de_projetos_com_retrieval_augmented_generation.rag;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

/** Tratamento tolerante da saída do modelo e das citações de fontes. */
public final class GeminiJson {
    private GeminiJson() {}

    /** Remove cercas de código e texto ao redor, devolvendo o objeto JSON mais externo. */
    public static String extractObject(String raw) {
        String text = Objects.toString(raw, "").strip();
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        return start >= 0 && end > start ? text.substring(start, end + 1) : text;
    }

    /** Normaliza uma citação como "[t12]", " T12 " ou "T12." para "T12". */
    public static String sourceId(String raw) {
        return Objects.toString(raw, "").replaceAll("[\\[\\]\\s.,;:()]", "").toUpperCase(Locale.ROOT);
    }

    public static List<String> sourceIds(List<String> raw) {
        if (raw == null) return List.of();
        return raw.stream().map(GeminiJson::sourceId).filter(id -> !id.isEmpty()).distinct().toList();
    }
}

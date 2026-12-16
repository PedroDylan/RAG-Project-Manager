package com.mendes15.gestor_de_projetos_com_retrieval_augmented_generation.rag;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Escolhe modelos do Gemini realmente disponíveis para a chave. Evita que a IA caia no modo
 * alternativo só porque o nome configurado foi descontinuado ou não existe para a conta.
 */
public final class ModelPicker {
    public record ModelInfo(String name, Set<String> methods) {}

    private static final String EXCLUDED =
            ".*(image|tts|audio|live|embedding|robotics|computer|vision|imagen|veo|native|learnlm|gemma|aqa|thinking|deep-research|customtools).*";

    private ModelPicker() {}

    public static String strip(String name) {
        String value = name == null ? "" : name.strip();
        return value.startsWith("models/") ? value.substring("models/".length()) : value;
    }

    public static String pickChat(List<ModelInfo> models, String configured) {
        List<String> names = models.stream()
                .filter(model -> model.methods() != null && model.methods().contains("generateContent"))
                .map(model -> strip(model.name()))
                .filter(name -> name.startsWith("gemini") && !name.matches(EXCLUDED))
                .toList();
        String wanted = strip(configured);
        if (names.isEmpty() || names.contains(wanted)) return wanted;
        for (String alias : List.of("gemini-flash-latest", "gemini-flash-lite-latest")) {
            if (names.contains(alias)) return alias;
        }
        for (String family : List.of("flash", "flash-lite")) {
            Optional<String> best = names.stream()
                    .filter(name -> name.contains(family))
                    .filter(name -> !family.equals("flash") || !name.contains("lite"))
                    .filter(ModelPicker::isStable)
                    .max(Comparator.naturalOrder());
            if (best.isPresent()) return best.get();
        }
        return names.stream().filter(name -> name.contains("flash")).max(Comparator.naturalOrder())
                .orElse(names.get(0));
    }

    public static String pickEmbedding(List<ModelInfo> models, String configured) {
        List<String> names = models.stream()
                .filter(model -> model.methods() != null && (model.methods().contains("embedContent")
                        || model.methods().contains("batchEmbedContents")))
                .map(model -> strip(model.name()))
                .filter(name -> name.contains("embedding"))
                .toList();
        String wanted = strip(configured);
        if (names.isEmpty() || names.contains(wanted)) return wanted;
        if (names.contains("gemini-embedding-001")) return "gemini-embedding-001";
        return names.stream().filter(name -> name.contains("gemini-embedding") && isStable(name))
                .max(Comparator.naturalOrder()).orElse(names.get(0));
    }

    private static boolean isStable(String name) {
        return !name.contains("preview") && !name.contains("exp");
    }
}

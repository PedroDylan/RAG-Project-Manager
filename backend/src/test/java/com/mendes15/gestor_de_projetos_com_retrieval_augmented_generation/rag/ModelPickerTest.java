package com.mendes15.gestor_de_projetos_com_retrieval_augmented_generation.rag;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ModelPickerTest {
    private static ModelPicker.ModelInfo chat(String name) {
        return new ModelPicker.ModelInfo("models/" + name, Set.of("generateContent", "countTokens"));
    }

    private static ModelPicker.ModelInfo embed(String name) {
        return new ModelPicker.ModelInfo("models/" + name, Set.of("embedContent", "batchEmbedContents"));
    }

    @Test void keepsConfiguredChatModelWhenAvailable() {
        var models = List.of(chat("gemini-2.5-flash"), chat("gemini-2.5-pro"));
        assertEquals("gemini-2.5-flash", ModelPicker.pickChat(models, "gemini-2.5-flash"));
    }

    @Test void prefersLatestAliasWhenConfiguredModelIsGone() {
        var models = List.of(chat("gemini-flash-latest"), chat("gemini-3.0-flash"), chat("gemini-2.5-pro"));
        assertEquals("gemini-flash-latest", ModelPicker.pickChat(models, "gemini-1.5-flash"));
    }

    @Test void picksNewestStableFlashAndSkipsSpecialModels() {
        var models = List.of(chat("gemini-2.5-flash"), chat("gemini-3.0-flash"), chat("gemini-3.0-flash-lite"),
                chat("gemini-3.0-flash-preview-05"), chat("gemini-3.0-flash-image"), chat("gemma-3-27b"));
        assertEquals("gemini-3.0-flash", ModelPicker.pickChat(models, "gemini-1.0-pro"));
    }

    @Test void fallsBackToConfiguredWhenListIsEmpty() {
        assertEquals("gemini-2.5-flash", ModelPicker.pickChat(List.of(), "models/gemini-2.5-flash"));
    }

    @Test void picksEmbeddingModel() {
        var models = List.of(chat("gemini-2.5-flash"), embed("gemini-embedding-001"), embed("text-embedding-004"));
        assertEquals("gemini-embedding-001", ModelPicker.pickEmbedding(models, "embedding-gone"));
        assertEquals("text-embedding-004", ModelPicker.pickEmbedding(models, "text-embedding-004"));
    }
}

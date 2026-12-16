package com.mendes15.gestor_de_projetos_com_retrieval_augmented_generation.rag;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class TextChunkerTest {
    @Test void shortTextBecomesSingleChunk() {
        List<String> chunks = TextChunker.split("# Política de aprovação", 1000, 150);
        assertEquals(1, chunks.size());
        assertEquals("# Política de aprovação", chunks.get(0));
    }

    @Test void blankTextHasNoChunks() {
        assertTrue(TextChunker.split("  \n\n ", 500, 50).isEmpty());
    }

    @Test void keepsMarkdownSectionContextInEveryChunk() {
        StringBuilder text = new StringBuilder("# Guia\n\n## Seção A\n\n");
        for (int i = 0; i < 30; i++) {
            text.append("Parágrafo ").append(i).append(" com várias palavras para encher o texto e testar a quebra. ")
                    .append("Segunda frase do parágrafo ").append(i).append(".\n\n");
        }
        text.append("## Seção B\n\nConteúdo final da seção B.");
        List<String> chunks = TextChunker.split(text.toString(), 600, 100);
        assertTrue(chunks.size() > 3);
        for (String chunk : chunks) {
            assertTrue(chunk.startsWith("# Guia\n## Seção"), chunk);
            assertTrue(chunk.length() <= 600 + 100, "trecho grande demais: " + chunk.length());
        }
        String last = chunks.get(chunks.size() - 1);
        assertTrue(last.startsWith("# Guia\n## Seção B"));
        assertFalse(last.contains("Seção A"));
        assertTrue(last.endsWith("Conteúdo final da seção B."));
    }

    @Test void overlapsConsecutiveChunks() {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < 20; i++) text.append("Frase número ").append(i).append(" do texto de teste. ");
        List<String> chunks = TextChunker.split(text.toString(), 300, 80);
        assertTrue(chunks.size() > 1);
        String firstTail = chunks.get(0).substring(chunks.get(0).length() - 20);
        assertTrue(chunks.get(1).contains(firstTail.strip().split(" ")[firstTail.strip().split(" ").length - 1]));
    }

    @Test void cutsTextWithoutSeparators() {
        List<String> chunks = TextChunker.split("x".repeat(5000), 500, 50);
        assertTrue(chunks.size() >= 10);
        for (String chunk : chunks) assertTrue(chunk.length() <= 500);
    }

    @Test void rejectsInvalidConfiguration() {
        assertThrows(IllegalArgumentException.class, () -> TextChunker.split("texto", 50, 10));
        assertThrows(IllegalArgumentException.class, () -> TextChunker.split("texto", 200, 200));
    }
}

package com.mendes15.gestor_de_projetos_com_retrieval_augmented_generation.rag;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class GeminiJsonTest {
    @Test void extractsObjectFromMarkdownFence() {
        String raw = "```json\n{\"resposta\":\"ok\",\"fontes\":[\"T1\"]}\n```";
        assertEquals("{\"resposta\":\"ok\",\"fontes\":[\"T1\"]}", GeminiJson.extractObject(raw));
    }

    @Test void keepsPlainJson() {
        assertEquals("{\"a\":1}", GeminiJson.extractObject(" {\"a\":1} "));
    }

    @Test void normalizesCitations() {
        assertEquals(List.of("T12", "D7", "P1"), GeminiJson.sourceIds(List.of("[t12]", " D7 ", "P1.", "[T12]")));
        assertEquals(List.of(), GeminiJson.sourceIds(null));
    }
}

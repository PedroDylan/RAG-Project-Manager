package com.mendes15.gestor_de_projetos_com_retrieval_augmented_generation.rag;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LexicalTest {
    @Test void ignoresAccentsCaseAndStopWords() {
        var terms = Lexical.terms("Quais tarefas estão em andamento?");
        assertTrue(terms.contains("tarefa"));
        assertTrue(terms.contains("andamento"));
        assertFalse(terms.contains("quais"));
        assertFalse(terms.contains("em"));
    }

    @Test void scoreIsFractionOfQueryTermsFound() {
        assertEquals(1.0, Lexical.score("Qual é o conteúdo da tarefa inicial?", "Tarefa 7: Tarefa inicial. Conteúdo inicial."));
        assertEquals(0.5, Lexical.score("política aprovação", "Política de qualidade"));
        assertEquals(0.0, Lexical.score("banco de dados", "Interface com o usuário"));
    }

    @Test void keepsShortCodesWithDigits() {
        assertTrue(Lexical.terms("T5 depende de T3").contains("t5"));
        assertEquals(1.0, Lexical.score("AURORA-742", "O código de aprovação é AURORA-742."));
    }

    @Test void emptyQueryScoresZero() {
        assertEquals(0.0, Lexical.score("de a o", "qualquer texto"));
    }
}

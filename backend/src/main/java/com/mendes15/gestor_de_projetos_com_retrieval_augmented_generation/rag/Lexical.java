package com.mendes15.gestor_de_projetos_com_retrieval_augmented_generation.rag;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/** Busca lexical simples (sem acentos, sem palavras vazias), usada junto da busca vetorial. */
public final class Lexical {
    private static final Set<String> STOP_WORDS = Set.of(
            "de", "da", "do", "das", "dos", "em", "na", "no", "nas", "nos", "um", "uma", "uns", "umas",
            "para", "por", "com", "sem", "que", "qual", "quais", "quem", "como", "onde", "quando", "quanto",
            "quantos", "quantas", "sao", "foi", "ser", "esta", "estao", "tem", "ter", "ha", "isso", "isto",
            "esse", "essa", "esses", "essas", "este", "aqui", "mais", "menos", "muito", "sobre", "entre",
            "ate", "seu", "sua", "seus", "suas", "meu", "minha", "nosso", "nossa", "ele", "ela", "eles",
            "elas", "mas", "ou", "ao", "aos", "pelo", "pela", "pelos", "pelas", "existe", "existem",
            "voce", "pode", "podem", "deve", "devem", "tambem", "ainda", "algum", "alguma", "todos", "todas");

    private Lexical() {}

    public static String normalize(String text) {
        return Normalizer.normalize(Objects.toString(text, ""), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }

    /** Termos relevantes do texto: normalizados, sem palavras vazias e com plural simplificado. */
    public static Set<String> terms(String text) {
        return Arrays.stream(normalize(text).split("[^\\p{L}\\p{N}]+"))
                .filter(word -> word.length() >= 3 || word.chars().anyMatch(Character::isDigit))
                .filter(word -> !STOP_WORDS.contains(word))
                .map(Lexical::stem)
                .collect(Collectors.toSet());
    }

    private static String stem(String word) {
        return word.length() > 4 && word.endsWith("s") ? word.substring(0, word.length() - 1) : word;
    }

    /** Fração dos termos da consulta presentes no texto (0 a 1). */
    public static double score(String query, String text) {
        Set<String> wanted = terms(query);
        if (wanted.isEmpty()) return 0;
        Set<String> found = terms(text);
        long hits = wanted.stream().filter(found::contains).count();
        return (double) hits / wanted.size();
    }
}

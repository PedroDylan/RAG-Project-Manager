package com.mendes15.gestor_de_projetos_com_retrieval_augmented_generation.rag;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Divide textos em trechos respeitando parágrafos e frases, com sobreposição entre trechos
 * vizinhos. Em Markdown, repete o título da seção no início de cada trecho para que o
 * embedding e a citação preservem o contexto.
 */
public final class TextChunker {
    private static final Pattern PARAGRAPH = Pattern.compile("\\n\\s*\\n");
    private static final Pattern SENTENCE = Pattern.compile("(?<=[.!?;:])\\s+");

    private TextChunker() {}

    public static List<String> split(String text, int size, int overlap) {
        if (size < 100 || overlap < 0 || overlap >= size) {
            throw new IllegalArgumentException("Configuração de chunk/overlap inválida.");
        }
        List<String> result = new ArrayList<>();
        String normalized = text.replace("\r\n", "\n").replace("\u0000", "").strip();
        if (normalized.isEmpty()) return result;

        State state = new State();
        for (String block : PARAGRAPH.split(normalized)) {
            String paragraph = block.strip();
            if (paragraph.isEmpty()) continue;
            if (isHeading(paragraph)) {
                state.flush(result);
                state.push(paragraph);
                continue;
            }
            int headingLength = state.prefixLength();
            for (String piece : pieces(paragraph, Math.max(100, size - headingLength - 4))) {
                int used = headingLength + state.body.length() + (state.body.length() > 0 ? 2 : 0);
                if (state.body.length() > 0 && used + piece.length() > size) {
                    String tail = tail(state.body.toString(), overlap);
                    state.flush(result);
                    state.body.append(tail);
                }
                if (state.body.length() > 0) state.body.append("\n\n");
                state.body.append(piece);
            }
        }
        state.flush(result);
        // Documento só de títulos: indexa os títulos para não perder o conteúdo.
        if (result.isEmpty() && !state.headings.isEmpty()) result.add(state.prefix());
        return result;
    }

    private static final class State {
        final StringBuilder body = new StringBuilder();
        final List<String> headings = new ArrayList<>();
        final List<Integer> levels = new ArrayList<>();

        void push(String heading) {
            int level = 0;
            while (level < heading.length() && heading.charAt(level) == '#') level++;
            while (!levels.isEmpty() && levels.get(levels.size() - 1) >= level) {
                levels.remove(levels.size() - 1);
                headings.remove(headings.size() - 1);
            }
            levels.add(level);
            headings.add(heading);
        }

        String prefix() { return String.join("\n", headings); }

        int prefixLength() { return headings.isEmpty() ? 0 : prefix().length() + 2; }

        void flush(List<String> out) {
            String value = body.toString().strip();
            body.setLength(0);
            if (value.isEmpty()) return;
            out.add(headings.isEmpty() ? value : prefix() + "\n\n" + value);
        }
    }

    private static boolean isHeading(String paragraph) {
        return paragraph.startsWith("#") && paragraph.indexOf('\n') < 0 && paragraph.length() <= 200;
    }

    /** Últimos caracteres do trecho anterior, alinhados ao início de uma palavra. */
    private static String tail(String body, int overlap) {
        if (overlap <= 0 || body.length() <= overlap) return "";
        int start = body.length() - overlap;
        while (start < body.length() && !Character.isWhitespace(body.charAt(start - 1))) start++;
        return start >= body.length() ? "" : body.substring(start).strip();
    }

    /** Quebra um parágrafo maior que o limite por frases e, em último caso, por palavras. */
    private static List<String> pieces(String paragraph, int limit) {
        List<String> out = new ArrayList<>();
        if (paragraph.length() <= limit) {
            out.add(paragraph);
            return out;
        }
        StringBuilder sb = new StringBuilder();
        for (String sentence : SENTENCE.split(paragraph)) {
            String s = sentence.strip();
            if (s.isEmpty()) continue;
            if (s.length() > limit) {
                if (sb.length() > 0) { out.add(sb.toString()); sb.setLength(0); }
                hardCut(s, limit, out);
            } else if (sb.length() > 0 && sb.length() + s.length() + 1 > limit) {
                out.add(sb.toString());
                sb.setLength(0);
                sb.append(s);
            } else {
                if (sb.length() > 0) sb.append(' ');
                sb.append(s);
            }
        }
        if (sb.length() > 0) out.add(sb.toString());
        return out;
    }

    private static void hardCut(String text, int limit, List<String> out) {
        int start = 0;
        while (start < text.length()) {
            int end = Math.min(start + limit, text.length());
            if (end < text.length()) {
                int space = text.lastIndexOf(' ', end);
                if (space > start + limit / 2) end = space;
            }
            String part = text.substring(start, end).strip();
            if (!part.isEmpty()) out.add(part);
            start = end;
        }
    }
}

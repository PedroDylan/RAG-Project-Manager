package com.mendes15.gestor_de_projetos_com_retrieval_augmented_generation.rag;

import java.time.LocalDate;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Monta os textos que o RAG indexa e entrega ao modelo. Trabalha com valores simples
 * (não com entidades JPA) para ser reutilizado na indexação, na resposta e nos testes.
 */
public final class KnowledgeText {
    private KnowledgeText() {}

    public record TaskView(long id, String titulo, String status, String prioridade, Integer complexidade,
                           LocalDate prazo, String responsavel, Long responsavelId, String coluna,
                           Set<String> tecnologias, String descricao, String requisitos,
                           List<String> prerequisitos, List<String> comentarios, Instant atualizadaEm) {}

    public record ProjectView(long id, String nome, String descricao, boolean arquivado, String gerente,
                              List<String> equipe, int totalTarefas) {}

    public static boolean isOpen(String status) {
        return !"CONCLUIDA".equals(status) && !"CANCELADA".equals(status);
    }

    /** {@code today} nulo omite o aviso de atraso, mantendo o texto estável para indexação. */
    public static String task(TaskView t, LocalDate today) {
        StringBuilder sb = new StringBuilder();
        sb.append("Tarefa ").append(t.id()).append(": ").append(t.titulo()).append('.');
        sb.append(" Status: ").append(t.status()).append('.');
        sb.append(" Prioridade: ").append(t.prioridade()).append('.');
        if (t.complexidade() != null) sb.append(" Complexidade: ").append(t.complexidade()).append(" (1 a 5).");
        if (t.prazo() != null) {
            sb.append(" Prazo: ").append(t.prazo());
            if (today != null && isOpen(t.status()) && t.prazo().isBefore(today)) {
                sb.append(" (ATRASADA há ").append(ChronoUnit.DAYS.between(t.prazo(), today)).append(" dia(s))");
            }
            sb.append('.');
        } else {
            sb.append(" Prazo: não definido.");
        }
        if (t.responsavel() == null) sb.append(" Responsável: sem responsável.");
        else sb.append(" Responsável: ").append(t.responsavel()).append(" (ID ").append(t.responsavelId()).append(").");
        if (t.coluna() != null) sb.append(" Coluna do quadro: ").append(t.coluna()).append('.');
        if (t.tecnologias() != null && !t.tecnologias().isEmpty()) {
            sb.append(" Tecnologias: ").append(String.join(", ", t.tecnologias())).append('.');
        }
        if (notBlank(t.descricao())) sb.append(" Descrição: ").append(limit(t.descricao(), 650)).append('.');
        if (notBlank(t.requisitos())) sb.append(" Requisitos: ").append(limit(t.requisitos(), 500)).append('.');
        if (t.prerequisitos() != null && !t.prerequisitos().isEmpty()) {
            sb.append(" Depende de: ").append(String.join("; ", t.prerequisitos())).append('.');
        }
        if (t.comentarios() != null && !t.comentarios().isEmpty()) {
            sb.append(" Comentários recentes: ")
                    .append(t.comentarios().stream().map(c -> limit(c, 300)).collect(Collectors.joining(" | ")))
                    .append('.');
        }
        if (t.atualizadaEm() != null) sb.append(" Última alteração: ").append(t.atualizadaEm()).append('.');
        return limit(sb.toString(), 3000);
    }

    public static String project(ProjectView p) {
        StringBuilder sb = new StringBuilder();
        sb.append("Projeto ").append(p.id()).append(": ").append(p.nome()).append('.');
        sb.append(" Situação: ").append(p.arquivado() ? "arquivado" : "ativo").append('.');
        if (notBlank(p.descricao())) sb.append(" Descrição: ").append(limit(p.descricao(), 1000)).append('.');
        if (p.gerente() != null) sb.append(" Gerente: ").append(p.gerente()).append('.');
        if (p.equipe() != null && !p.equipe().isEmpty()) {
            sb.append(" Equipe: ").append(String.join(", ", p.equipe())).append('.');
        }
        sb.append(" Total de tarefas: ").append(p.totalTarefas()).append('.');
        return limit(sb.toString(), 3000);
    }

    public static String limit(String text, int max) {
        String value = Objects.toString(text, "");
        return value.length() > max ? value.substring(0, max) : value;
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }
}

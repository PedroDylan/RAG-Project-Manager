package com.mendes15.gestor_de_projetos_com_retrieval_augmented_generation.rag;

import lombok.Data;
import lombok.ToString;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "rag")
public class RagProperties {
    private boolean enabled = false;
    @ToString.Exclude
    private String apiKey = "";
    private String chatModel = "gemini-2.5-flash";
    private String embeddingModel = "gemini-embedding-001";
    /** Se o modelo configurado não existir para a chave, escolhe um equivalente disponível. */
    private boolean autoSelectModels = true;
    private int dimensions = 768;
    private int timeoutSeconds = 60;
    private int maxOutputTokens = 4096;
    /** Orçamento de raciocínio do modelo (0 desliga em modelos que permitem). Nulo não envia o campo. */
    private Integer thinkingBudget = null;
    private int topK = 8;
    private double minimumSimilarity = 0.25;
    private int chunkSize = 1000;
    private int overlap = 150;
    private int maxTextChars = 200000;
    private int maxChunks = 300;
    /** Quantidade de textos por chamada de embeddings (máximo de 100 no Gemini). */
    private int batchSize = 50;
    /** Indexa projetos e tarefas automaticamente (ao consultar e periodicamente). */
    private boolean autoSync = true;
    private long syncIntervalMs = 600000;
}

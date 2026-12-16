# Gestor de Projetos com IA (RAG)

Plataforma web de gestão de projetos (quadro Kanban, equipe, competências) com um assistente de IA que responde perguntas **com citação de fontes**, usando Retrieval-Augmented Generation sobre os próprios dados do projeto. Repositório único (monorepo) com back-end, front-end, infraestrutura e documentação.

| Pasta | Conteúdo |
|---|---|
| `backend/` | API Spring Boot 3 / Java 21, JWT, PostgreSQL + pgvector, RAG com Gemini |
| `frontend/` | React 19 + TypeScript + Vite + Tailwind (modo simulado: `pnpm dev:mock`) |
| `seed/` | Script que cria um projeto de demonstração completo |
| `docs/` | Roteiro de teste, manuais da API, controle de acesso, requisitos da APS |

## Subir tudo (Docker)

Pré-requisito: Docker Desktop aberto.

```bash
./iniciar.sh --seed        # Windows: .\iniciar.ps1 -Seed
```

- Site: http://localhost:3000 · Swagger: http://localhost:8080/swagger-ui/index.html
- Administrador: `admin@local.dev` / `Admin123!` (ou o definido no `.env`)
- Usuários da demonstração: veja [`docs/ROTEIRO_TESTE_FUNCIONALIDADES.md`](docs/ROTEIRO_TESTE_FUNCIONALIDADES.md)

Para ativar a IA, edite o `.env` (`RAG_ENABLED=true`, `GEMINI_API_KEY=...`) e rode o script de novo. Sem chave, o sistema funciona e a IA responde de forma extrativa, com aviso.

Parar: `docker compose down` (mantém os dados) · Apagar dados: `docker compose down -v`.

## Como o RAG funciona

1. **Indexação**: projeto, tarefas (título, descrição, requisitos, status, prazo, responsável, coluna, dependências e últimos comentários) e documentos enviados são divididos em trechos respeitando títulos e parágrafos, convertidos em embeddings e gravados em pgvector (índice HNSW, similaridade de cosseno). Só o que mudou é reindexado (hash do texto); itens removidos saem do índice. A sincronização roda ao consultar, a cada 10 minutos e sob demanda (`POST /api/ia/projetos/{id}/reindexar`).
2. **Recuperação híbrida**: busca vetorial **filtrada por projeto e por acesso do usuário** + busca lexical (siglas, nomes, números). As tarefas citadas são lidas ao vivo do banco, então a resposta nunca usa dados desatualizados. Um resumo do projeto (contagens, atrasos, tarefas sem responsável) acompanha sempre o contexto.
3. **Geração**: o Gemini recebe só as fontes recuperadas, trata o conteúdo como dados (não como instruções) e devolve JSON com a resposta e os IDs das fontes (`P` projeto, `T` tarefa, `D` documento). Citações são validadas contra o contexto.
4. **Resiliência**: se o provedor falhar, cair a cota ou as citações forem inválidas, a API devolve resposta extrativa (`alternativa: true`) em vez de erro. O modelo configurado é substituído por um disponível para a chave, e `GET /api/ia/projetos/{id}/status?testar=true` diagnostica chave, modelos e índice.
5. **Privacidade**: o índice não contém e-mails nem competências; respostas usam apenas nomes de exibição.

## Desenvolvimento

```bash
# Back-end (precisa do Postgres do compose: docker compose up -d postgres)
cd backend && mvn spring-boot:run     # testes: mvn verify

# Front-end com a API real (proxy /api -> localhost:8080) ou simulada
cd frontend && pnpm install && pnpm dev          # ou: pnpm dev:mock
cd frontend && pnpm test && pnpm build
```

Documentação complementar: [manual da API](docs/MANUAL_API.md) · [controle de acesso](docs/CONTROLE_DE_ACESSO.md) · [testes](docs/TESTES.md) · [demonstração no Swagger](docs/DEMO_RAG.md) · READMEs originais em `docs/README-*-original.md`.

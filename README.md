# Gestor de Projetos com IA (RAG)

[![CI](https://github.com/PedroDylan/rag-project-manager/actions/workflows/ci.yml/badge.svg)](https://github.com/PedroDylan/rag-project-manager/actions/workflows/ci.yml)

Plataforma web de gestão de projetos (quadro Kanban, equipe, competências) com um assistente de IA que responde perguntas **com citação de fontes**, usando Retrieval-Augmented Generation sobre os próprios dados do projeto. Repositório único (monorepo) com back-end, front-end, infraestrutura e documentação.

| Pasta | Conteúdo |
|---|---|
| `backend/` | API Spring Boot 3 / Java 21, JWT, PostgreSQL + pgvector, RAG com Gemini |
| `frontend/` | React 19 + TypeScript + Vite + Tailwind (modo simulado: `pnpm dev:mock`) |
| `seed/` | Script que cria um projeto de demonstração completo |
| `docs/` | Roteiro de teste, manuais da API, controle de acesso, requisitos da APS |

## Funcionalidades

**Gestão de projetos**

- Cadastro e login com papéis de acesso (Membro, Gerente e Administrador), com senhas protegidas por BCrypt e autenticação JWT.
- Projetos, equipes e quadros Kanban com colunas personalizáveis.
- Tarefas com título, descrição, prioridade, prazo, tecnologias e responsável, que se movem entre colunas por arrastar e soltar, com **histórico** de todas as mudanças.
- Competências de cada integrante, comentários, anexos e dependências entre tarefas.

**Inteligência artificial (sempre com a decisão final nas mãos das pessoas)**

- **Recomendação de responsável**: a IA ranqueia os integrantes pela aderência às competências, carga e histórico, e justifica a escolha. O gerente aceita, ajusta ou recusa, e a decisão fica registrada para auditoria.
- **Assistente com RAG**: perguntas em linguagem natural sobre as tarefas, os comentários, as dependências e os documentos enviados, com **fontes citadas** em cada resposta (`T` tarefa, `P` projeto, `D` documento). Clicar em uma fonte de tarefa abre a tarefa.
- **Resumo do andamento, alertas de gargalo, geração de descrição e sugestão de dependências**, sempre como proposta para o gerente revisar.
- **Base de conhecimento**: o administrador envia documentos (PDF, Markdown ou texto) a cada projeto, e o conteúdo passa a responder perguntas.
- **Sem o LLM o sistema continua funcionando**: se o provedor cair ou a cota acabar, a IA devolve os dados recuperados em vez de uma resposta inventada.

## Telas

> As imagens ficam em [`docs/imagens`](docs/imagens).

| | |
|---|---|
| ![Login](docs/imagens/01-login.png) **Login** | ![Projetos](docs/imagens/02-projetos.png) **Projetos** |
| ![Quadro Kanban](docs/imagens/03-quadro-kanban.png) **Quadro Kanban** com tarefas atrasadas e sem responsável | ![Detalhe da tarefa](docs/imagens/04-detalhe-tarefa.png) **Tarefa** com comentários, dependências e histórico |
| ![Recomendação de responsável](docs/imagens/05-recomendacao-responsavel.png) **Recomendação de responsável** com justificativa | ![Equipe e competências](docs/imagens/06-equipe-competencias.png) **Equipe e competências** |
| ![Assistente de IA](docs/imagens/07-assistente-ia.png) **Assistente de IA** com fontes citadas | |

## Papéis de acesso

| Papel | O que pode fazer |
|---|---|
| **Membro** | Move tarefas, comenta e anexa arquivos, mantém as próprias competências e consulta o assistente |
| **Gerente** | Tudo o que o Membro faz, mais organizar projetos, equipes e tarefas, aceitar, ajustar ou recusar recomendações da IA e acompanhar resumos e gargalos |
| **Administrador** | Envia documentos para o RAG, configura regras e vocabulário de domínio e gerencia usuários e papéis |

As regras são aplicadas no back-end, não apenas escondidas na tela. Detalhes em [`docs/CONTROLE_DE_ACESSO.md`](docs/CONTROLE_DE_ACESSO.md).

## Arquitetura e tecnologias

```mermaid
flowchart LR
    U["Navegador"] --> F["Frontend<br/>React + TypeScript"]
    F --> B["Backend Spring Boot<br/>Controller, Service, Repository<br/>Módulo RAG, Spring Security + JWT"]
    B --> D[("PostgreSQL + pgvector")]
    B -.-> G["Google Gemini<br/>(serviço externo)"]
```

Os três blocos da esquerda sobem juntos com o Docker Compose. O acesso ao Gemini é isolado por interfaces e, se ele estiver fora do ar, o sistema segue com uma alternativa por pontuação simples.

| Camada | Tecnologias |
|---|---|
| Back-end | Java 21, Spring Boot 3, Spring Security, JWT, JPA/Hibernate, springdoc (OpenAPI) |
| Front-end | React 19, TypeScript, Vite, Tailwind CSS |
| Dados e busca | PostgreSQL 15 com pgvector (índice HNSW) |
| IA | Google Gemini (geração e embeddings) |
| Infraestrutura | Docker e Docker Compose, GitHub Actions |
| Testes | JUnit e Testcontainers (back-end), Vitest e Testing Library (front-end) |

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

## Repositórios originais

Este repositório unifica, em um só lugar, o trabalho feito originalmente em dois repositórios da equipe:

- Back-end: [aldairmendes/gestor-de-projetos-com-retrieval-augmented-generation](https://github.com/aldairmendes/gestor-de-projetos-com-retrieval-augmented-generation)
- Front-end: [juliaabre/gestor-de-projetos-frontend](https://github.com/juliaabre/gestor-de-projetos-frontend)

## Equipe

Projeto da disciplina de Análise e Projeto de Sistemas, do IFCE, Campus Maracanaú (dezembro de 2026).

- Aldair Mendes ([@aldairmendes](https://github.com/aldairmendes))
- Julia Silva Abreu ([@juliaabre](https://github.com/juliaabre))
- Pedro Dylan Freires Fernandes ([@PedroDylan](https://github.com/PedroDylan))

## Licença

Distribuído sob a licença GPL v3. Veja o arquivo [`LICENSE`](LICENSE).

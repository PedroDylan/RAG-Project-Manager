# Roteiro de teste das funcionalidades (pelo site)

Dois caminhos levam ao mesmo cenário: **A) automático** (um comando cria tudo) e **B) manual** (você cria cada elemento no site, ideal para mostrar ao vivo). Nos dois, o final é o mesmo: perguntas à IA com respostas conferíveis.

## 0. Pré-requisitos

1. Ambiente no ar: `./iniciar.sh` (Linux/macOS/Git Bash) ou `.\iniciar.ps1` (Windows). Site em `http://localhost:3000`.
2. Para a IA responder de verdade, edite o `.env`: `RAG_ENABLED=true` e `GEMINI_API_KEY=<sua chave>` (gratuita em aistudio.google.com/apikey). Depois rode o script de novo.
3. Sem chave, tudo funciona, exceto a síntese do modelo: a IA devolve **resposta extrativa** (dados brutos das fontes) com um aviso. O painel do assistente mostra o motivo.

## A) Cenário automático

```bash
./iniciar.sh --seed          # Windows: .\iniciar.ps1 -Seed
# ou, com o ambiente já no ar:
docker compose --profile seed run --rm seed
```

Cria o projeto **Plataforma Aurora (demonstração)** com 4 usuários, competências, 9 tarefas (algumas atrasadas, duas sem responsável), 5 dependências, 7 comentários e um documento de política de entrega. O script é seguro para rodar de novo (não duplica).

| Usuário | Senha | Papel no projeto |
|---|---|---|
| `ana@demo.local` | `Demo@12345` | Gerente |
| `bruno@demo.local` | `Demo@12345` | Integrante (back-end) |
| `carla@demo.local` | `Demo@12345` | Integrante (front-end) |
| `diego@demo.local` | `Demo@12345` | Integrante (dados) |
| `admin@local.dev` | do `.env` | Administrador (envia documentos) |

## B) Cenário manual (criar pelo site)

Entre como administrador e crie as contas pela tela **Criar conta** (ou use as do seed). Depois, na ordem:

1. **Projeto**: em *Projetos* → *Novo projeto*. Nome: `Plataforma Aurora`. Descrição: `Sistema de pedidos com autenticação, API REST e busca semântica.` Adicione 3 integrantes.
2. **Competências** (cada pessoa, em *Equipe* → o próprio cartão → editar): Java/BACKEND 5, React/FRONTEND 5, Python/DADOS 5. Tipos aceitos: FRONTEND, BACKEND, MOBILE, BANCO_DE_DADOS, DEVOPS, TESTES, DESIGN, DADOS, GESTAO.
3. **Tarefas** (como gerente, aba *Quadro* → *Adicionar tarefa*). Crie ao menos:
   - `Implementar API REST de pedidos` — EM_ANDAMENTO, prioridade ALTA, prazo **no passado**, tecnologias `Java, Spring Boot`, responsável: integrante de back-end.
   - `Criar tela de login` — PENDENTE, tecnologias `React, TypeScript`, **sem responsável**.
   - `Pipeline de embeddings` — PENDENTE, tecnologias `Python, pgvector`.
4. **Dependência**: abra `Criar tela de login` → *Dependências* (editar tarefa) → adicione `Implementar API REST de pedidos`.
5. **Comentários**: na API de pedidos, comente `Bloqueado: aguardando definição do tempo de expiração do token.`
6. **Documento** (administrador, menu *Base de conhecimento*): envie [`exemplos/politica-de-entrega.md`](exemplos/politica-de-entrega.md) ao projeto.

## 1. Testar o assistente (aba *Assistente IA* do projeto)

Entre como **ana** (gerente). No topo do painel há a barra **Estado da IA**: confirme "IA configurada" e use **Testar conexão** (faz uma chamada real) e **Reindexar conhecimento**. Depois pergunte (há botões de exemplo):

| Pergunta | O que deve aparecer | O que prova |
|---|---|---|
| Quais tarefas estão em atraso e quem é o responsável? | API de pedidos, autenticação (bruno) e documentação (sem responsável), citando as tarefas `T..` | Dados vivos das tarefas (prazo, status, responsável) |
| Quais tarefas dependem de outras para começar? | Autenticação depende da API; login depende da autenticação… | Dependências indexadas |
| O que foi comentado sobre a autenticação? | Expiração de 2 horas combinada com o cliente | Comentários indexados |
| Quais tarefas ainda não têm responsável? | CI e documentação | Resumo estruturado do projeto |
| Qual é o código de aprovação de emergência e a janela de implantação? | `AURORA-742`; terças, 22h às 23h (Fortaleza) | RAG sobre documento (fonte `D..`) |
| Resuma o andamento do projeto. | Visão geral com contagens e riscos | Fonte `P..` |

Em todas, confira os **chips de fontes** abaixo da resposta (clicar numa fonte de tarefa abre a tarefa). `alternativa: false` na API indica síntese do modelo; `true` indica resposta extrativa (a IA estava indisponível ou citou fontes inválidas).

**Privacidade** (RNF03): entre como **diego** e pergunte sobre o código de aprovação — ele integra o projeto, então vê; crie um segundo projeto sem o diego e pergunte lá: as fontes do primeiro **não** aparecem. Nenhuma resposta traz e-mails.

## 2. Demais funções de IA

1. **Resumo e gargalos** (ana, mesma aba): *Resumo do andamento* (com ou sem período pelo prazo) e *Alertas de gargalo* (bruno concentra tarefas atrasadas).
2. **Recomendação de responsável**: abra `Pipeline de CI` (sem responsável) → o botão de recomendação de responsável. O ranking usa as competências; aceite, ajuste ou recuse e veja o registro.
3. **Descrição por IA**: numa tarefa salva → *Gerar descrição* com a instrução `Detalhe critérios de aceitação`. O gerente revisa antes de editar.
4. **Sugestão de dependências**: abra `Gerar relatório mensal` → *Sugerir dependências com IA*; deve apontar a API de pedidos.
5. **Resiliência** (RNF05): no `.env`, ponha uma `GEMINI_API_KEY` inválida e reinicie o back-end. O sistema continua funcionando; o assistente mostra o último erro e responde de forma extrativa.

## 3. Verificação pelo Swagger (`/swagger-ui/index.html`)

`POST /api/v1/auth/login` → *Authorize* → `GET /api/ia/projetos/{id}/status?testar=true` → `POST /api/ia/projetos/{id}/reindexar` → `POST /api/ia/projetos/{id}/busca` (mostra as fontes recuperadas, sem gerar texto) → `POST /api/ia/consultar?projetoId={id}`.

## 4. Problemas comuns

| Sintoma | Causa provável | Ação |
|---|---|---|
| Barra diz "IA desabilitada" | `RAG_ENABLED=false` | Ajuste o `.env` e rode `./iniciar.sh` |
| "Chave ausente" | `GEMINI_API_KEY` vazia | Informe a chave |
| Testar conexão falha com HTTP 400/403 | Chave inválida ou sem acesso ao modelo | Gere outra chave; o sistema tenta escolher um modelo disponível sozinho |
| HTTP 429 | Cota gratuita esgotada | Aguarde alguns minutos; há novas tentativas automáticas |
| Respostas só com dados brutos | Modelo indisponível ou citação inválida | Veja *Último erro do provedor* na barra; use **Reindexar** |
| Tarefa nova não aparece nas respostas | Índice ainda não sincronizou | A consulta sincroniza antes de responder; ou clique em **Reindexar** |

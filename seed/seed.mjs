#!/usr/bin/env node
// Popula o sistema com um projeto de demonstração completo (usuários, equipe, competências,
// tarefas, dependências, comentários e um documento) para testar as funcionalidades de IA/RAG.
// Uso: node seed/seed.mjs            (Node 20+; sem dependências)
// Variáveis: API_URL (padrão http://localhost:8080), ADMIN_EMAIL, ADMIN_PASSWORD, DEMO_PASSWORD.
import { readFile } from "node:fs/promises";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const API = (process.env.API_URL ?? "http://localhost:8080").replace(/\/$/, "");
const ADMIN_EMAIL = process.env.ADMIN_EMAIL ?? "admin@local.dev";
const ADMIN_PASSWORD = process.env.ADMIN_PASSWORD ?? "";
const DEMO_PASSWORD = process.env.DEMO_PASSWORD ?? "Demo@12345";
const PROJECT_NAME = "Plataforma Aurora (demonstração)";
const here = dirname(fileURLToPath(import.meta.url));

const log = (message) => console.log(message);

async function call(method, path, { token, body, form } = {}) {
  const headers = {};
  if (token) headers.Authorization = `Bearer ${token}`;
  let payload;
  if (form) payload = form;
  else if (body !== undefined) {
    headers["Content-Type"] = "application/json";
    payload = JSON.stringify(body);
  }
  const response = await fetch(`${API}${path}`, { method, headers, body: payload });
  const text = await response.text();
  let data = text;
  try { data = text ? JSON.parse(text) : null; } catch { /* resposta em texto puro (JWT) */ }
  return { ok: response.ok, status: response.status, data };
}

async function must(promise, what) {
  const result = await promise;
  if (!result.ok) {
    const detail = typeof result.data === "string" ? result.data : JSON.stringify(result.data);
    throw new Error(`${what} falhou (HTTP ${result.status}): ${detail?.slice(0, 300)}`);
  }
  return result.data;
}

const day = (offset) => {
  const date = new Date();
  date.setDate(date.getDate() + offset);
  return date.toISOString().slice(0, 10);
};

const USERS = [
  { key: "ana", username: "ana.gerente", email: "ana@demo.local" },
  { key: "bruno", username: "bruno.backend", email: "bruno@demo.local" },
  { key: "carla", username: "carla.frontend", email: "carla@demo.local" },
  { key: "diego", username: "diego.dados", email: "diego@demo.local" },
];

const SKILLS = {
  ana: [["Gestão de projetos", "GESTAO", 5], ["Scrum", "GESTAO", 4]],
  bruno: [["Java", "BACKEND", 5], ["Spring Boot", "BACKEND", 5], ["PostgreSQL", "BANCO_DE_DADOS", 4], ["Docker", "DEVOPS", 3]],
  carla: [["React", "FRONTEND", 5], ["TypeScript", "FRONTEND", 4], ["Figma", "DESIGN", 3], ["Testes E2E", "TESTES", 3]],
  diego: [["Python", "DADOS", 5], ["pgvector", "BANCO_DE_DADOS", 4], ["Embeddings", "DADOS", 4], ["Java", "BACKEND", 2]],
};

// owner: chave do usuário ou null (sem responsável). status/prioridade conforme o backend.
const TASKS = [
  { key: "modelagem", titulo: "Modelar o banco de dados do módulo de pedidos", status: "CONCLUIDA", prioridade: "ALTA", complexidade: 3, prazo: day(-12), owner: "bruno", tec: ["PostgreSQL", "JPA"],
    conteudo: "Definir tabelas de pedidos, itens e pagamentos, com chaves e índices.", requisitos: "Diagrama ER aprovado pelo gerente; scripts de migração versionados." },
  { key: "api", titulo: "Implementar API REST de pedidos", status: "EM_ANDAMENTO", prioridade: "ALTA", complexidade: 4, prazo: day(-3), owner: "bruno", tec: ["Java", "Spring Boot"],
    conteudo: "Endpoints de criação, consulta e cancelamento de pedidos com validação e paginação.", requisitos: "Cobertura de testes acima de 80%; documentação no Swagger." },
  { key: "auth", titulo: "Implementar autenticação com JWT", status: "EM_ANDAMENTO", prioridade: "URGENTE", complexidade: 4, prazo: day(-1), owner: "bruno", tec: ["Spring Security", "JWT"],
    conteudo: "Login, registro e proteção das rotas por papel, com expiração configurável do token.", requisitos: "Senhas com hash; token no cabeçalho Authorization." },
  { key: "telas", titulo: "Criar telas de listagem e detalhe de pedidos", status: "PENDENTE", prioridade: "MEDIA", complexidade: 3, prazo: day(6), owner: "carla", tec: ["React", "TypeScript"],
    conteudo: "Tela de listagem com filtros e tela de detalhe com histórico do pedido.", requisitos: "Responsivo; acessível por teclado." },
  { key: "login", titulo: "Criar tela de login e cadastro", status: "EM_ANDAMENTO", prioridade: "ALTA", complexidade: 2, prazo: day(2), owner: "carla", tec: ["React", "Zod"],
    conteudo: "Formulários com validação e mensagens de erro claras, integrados à API de autenticação.", requisitos: "Depende do endpoint de login." },
  { key: "embeddings", titulo: "Pipeline de embeddings para busca semântica", status: "PENDENTE", prioridade: "ALTA", complexidade: 5, prazo: day(10), owner: "diego", tec: ["Python", "pgvector"],
    conteudo: "Gerar embeddings dos documentos e tarefas e armazenar em pgvector com índice HNSW.", requisitos: "Reindexação incremental; filtro por projeto." },
  { key: "ci", titulo: "Configurar pipeline de CI no GitHub Actions", status: "PENDENTE", prioridade: "MEDIA", complexidade: 2, prazo: day(14), owner: null, tec: ["GitHub Actions", "Docker"],
    conteudo: "Executar testes do back e do front e construir as imagens a cada pull request.", requisitos: "Falha o pipeline se algum teste quebrar." },
  { key: "docs", titulo: "Escrever documentação de implantação", status: "PENDENTE", prioridade: "BAIXA", complexidade: 1, prazo: day(-5), owner: null, tec: ["Markdown"],
    conteudo: "Descrever como subir o ambiente com Docker e configurar variáveis de ambiente.", requisitos: "Passo a passo testado em máquina limpa." },
  { key: "relatorio", titulo: "Gerar relatório mensal de desempenho da equipe", status: "PENDENTE", prioridade: "MEDIA", complexidade: 3, prazo: day(20), owner: "diego", tec: ["SQL", "Python"],
    conteudo: "Consolidar tarefas concluídas, atrasos e carga por integrante.", requisitos: "Exportar em CSV." },
];

const DEPENDENCIES = [["api", "modelagem"], ["auth", "api"], ["login", "auth"], ["telas", "api"], ["relatorio", "api"]];

const COMMENTS = [
  ["api", "bruno", "Endpoints de criação e consulta prontos; falta o cancelamento com regra de estorno."],
  ["api", "ana", "Priorizem o cancelamento: o cliente pediu essa regra para a próxima demonstração."],
  ["auth", "bruno", "Bloqueado: aguardando a definição do tempo de expiração do token com o cliente."],
  ["auth", "ana", "Combinei 2 horas de expiração com o cliente; podem seguir."],
  ["login", "carla", "A tela está pronta, mas depende do endpoint de login para testar o fluxo completo."],
  ["embeddings", "diego", "Vou usar dimensão 768 e índice HNSW com distância de cosseno."],
  ["docs", "ana", "Está atrasada por falta de responsável; alguém pode assumir?"],
];

async function login(email, password) {
  const result = await call("POST", "/api/v1/auth/login", { body: { email, password } });
  return result.ok ? String(result.data).trim() : null;
}

async function ensureUser(user) {
  let token = await login(user.email, DEMO_PASSWORD);
  if (!token) {
    const created = await call("POST", "/api/v1/auth/register", { body: { username: user.username, email: user.email, password: DEMO_PASSWORD } });
    if (!created.ok && created.status !== 409) throw new Error(`Cadastro de ${user.email} falhou (HTTP ${created.status}).`);
    token = await login(user.email, DEMO_PASSWORD);
  }
  if (!token) throw new Error(`Não foi possível autenticar ${user.email}. Defina DEMO_PASSWORD com a senha já usada.`);
  return token;
}

async function main() {
  log(`API: ${API}`);
  const health = await call("GET", "/v3/api-docs").catch(() => null);
  if (!health?.ok) throw new Error(`API indisponível em ${API}. Suba o ambiente antes (docker compose up -d).`);
  if (!ADMIN_PASSWORD) throw new Error("Defina ADMIN_PASSWORD (a mesma do .env) para o seed.");

  const adminToken = await login(ADMIN_EMAIL, ADMIN_PASSWORD);
  if (!adminToken) throw new Error("Login do administrador falhou: confira ADMIN_EMAIL e ADMIN_PASSWORD.");

  const tokens = {};
  for (const user of USERS) tokens[user.key] = await ensureUser(user);
  const directory = await must(call("GET", "/api/usuarios", { token: adminToken }), "Listar usuários");
  const ids = {};
  for (const user of USERS) {
    const found = directory.find((item) => item.email === user.email);
    if (!found) throw new Error(`Usuário ${user.email} não apareceu no diretório.`);
    ids[user.key] = found.id;
  }
  // O envio de documentos é restrito a administradores que também integram a equipe do projeto.
  const adminEntry = directory.find((item) => item.email === ADMIN_EMAIL);
  log(`Usuários prontos: ${USERS.map((u) => `${u.username} (id ${ids[u.key]})`).join(", ")}`);

  const projects = await must(call("GET", "/api/projetos", { token: tokens.ana }), "Listar projetos");
  let project = projects.find((item) => item.nome === PROJECT_NAME);
  const alreadySeeded = Boolean(project);
  if (!project) {
    project = await must(call("POST", "/api/projetos", { token: tokens.ana, body: {
      nome: PROJECT_NAME,
      descricao: "Sistema de pedidos com autenticação, API REST, interface web e busca semântica. Projeto de demonstração para testar o assistente de IA (RAG).",
      equipeIds: [ids.bruno, ids.carla, ids.diego, ...(adminEntry ? [adminEntry.id] : [])],
    } }), "Criar projeto");
    log(`Projeto criado: ${project.nome} (id ${project.id}); gerente: ana.gerente`);
  } else log(`Projeto já existe (id ${project.id}); tarefas não serão duplicadas.`);

  for (const user of USERS) {
    const skills = SKILLS[user.key].map(([tecnologia, tipoAtividade, nivel]) => ({ tecnologia, tipoAtividade, nivel }));
    const result = await call("PUT", `/api/usuarios/${ids[user.key]}/competencias`, { token: tokens[user.key], body: { competencias: skills } });
    if (!result.ok) log(`  aviso: competências de ${user.username} não gravadas (HTTP ${result.status}).`);
  }
  log("Competências cadastradas.");

  const taskIds = {};
  if (!alreadySeeded) {
    for (const task of TASKS) {
      const created = await must(call("POST", "/api/tarefas", { token: tokens.ana, body: {
        titulo: task.titulo, conteudo: task.conteudo, requisitos: task.requisitos, status: task.status,
        prioridade: task.prioridade, complexidade: task.complexidade, prazo: task.prazo,
        tecnologias: task.tec, projetoId: project.id, responsavelId: task.owner ? ids[task.owner] : null,
      } }), `Criar tarefa "${task.titulo}"`);
      taskIds[task.key] = created.id;
    }
    log(`${TASKS.length} tarefas criadas.`);
    for (const [task, prerequisite] of DEPENDENCIES) {
      await must(call("PUT", `/api/tarefas/${taskIds[task]}/dependencias/${taskIds[prerequisite]}`, { token: tokens.ana }), "Registrar dependência");
    }
    log(`${DEPENDENCIES.length} dependências registradas.`);
    for (const [task, author, texto] of COMMENTS) {
      await must(call("POST", `/api/tarefas/${taskIds[task]}/comentarios`, { token: tokens[author], body: { texto } }), "Comentar tarefa");
    }
    log(`${COMMENTS.length} comentários publicados.`);
  }

  // Documento de apoio para o RAG (só funciona com RAG_ENABLED=true e GEMINI_API_KEY válida).
  const docs = await call("GET", `/api/projetos/${project.id}/documentos`, { token: adminToken });
  if (docs.ok && !docs.data.some((item) => item.nome === "politica-de-entrega.md")) {
    const form = new FormData();
    form.append("arquivo", new Blob([await readFile(join(here, "..", "docs", "exemplos", "politica-de-entrega.md"))], { type: "text/markdown" }), "politica-de-entrega.md");
    const upload = await call("POST", `/api/admin/projetos/${project.id}/documentos`, { token: adminToken, form });
    log(upload.ok ? `Documento indexado (${upload.data.trechos} trecho(s)).` : `  aviso: documento não enviado (HTTP ${upload.status}). Ative RAG_ENABLED e GEMINI_API_KEY e rode de novo.`);
  }

  const reindex = await call("POST", `/api/ia/projetos/${project.id}/reindexar`, { token: tokens.ana });
  if (reindex.ok) log(`Reindexação: ${reindex.data.mensagem} (${reindex.data.indexados} indexado(s)).`);
  else log(`  aviso: reindexação não executada (HTTP ${reindex.status}).`);

  log("\nPronto. Entre no site com:");
  for (const user of USERS) log(`  ${user.email} / ${DEMO_PASSWORD}${user.key === "ana" ? "   (gerente do projeto)" : ""}`);
  log(`Projeto: "${PROJECT_NAME}". Siga docs/ROTEIRO_TESTE_FUNCIONALIDADES.md.`);
}

main().catch((error) => { console.error(`\nErro: ${error.message}`); process.exit(1); });

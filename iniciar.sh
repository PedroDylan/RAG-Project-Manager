#!/usr/bin/env bash
# Linux/macOS/Git Bash: cria o .env (se faltar) e sobe o ambiente. Use --seed para criar os dados de demonstração.
set -euo pipefail
cd "$(dirname "$0")"

command -v docker >/dev/null || { echo "Instale o Docker Desktop e abra-o antes."; exit 1; }
docker info >/dev/null 2>&1 || { echo "O Docker não está em execução. Abra o Docker Desktop."; exit 1; }

if [ ! -f .env ]; then
  sed "s|^JWT_SECRET_KEY=.*|JWT_SECRET_KEY=$(head -c 32 /dev/urandom | base64)|" .env.example > .env
  echo ".env criado. Para usar a IA, edite RAG_ENABLED=true e GEMINI_API_KEY e rode novamente."
fi

docker compose up --build -d
echo "Aguardando o back-end ficar pronto (a primeira vez leva alguns minutos)..."
until [ "$(docker compose ps backend --format '{{.Health}}' 2>/dev/null)" = "healthy" ]; do sleep 5; done

if [ "${1:-}" = "--seed" ]; then docker compose --profile seed run --rm seed; fi

set -a; . ./.env; set +a
echo
echo "Front:   http://localhost:${FRONTEND_PORT:-3000}"
echo "Swagger: http://localhost:${BACKEND_PORT:-8080}/swagger-ui/index.html"
echo "Admin:   ${ADMIN_EMAIL} / ${ADMIN_PASSWORD}"

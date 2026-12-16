# syntax=docker/dockerfile:1

# ---- build: gera os arquivos estáticos com Vite
FROM node:22-alpine AS build
WORKDIR /app
ENV COREPACK_ENABLE_DOWNLOAD_PROMPT=0
RUN corepack enable
COPY package.json pnpm-lock.yaml pnpm-workspace.yaml ./
RUN --mount=type=cache,target=/root/.local/share/pnpm/store pnpm install --frozen-lockfile
COPY . .
# Vazio: o navegador chama /api no mesmo endereço e o Nginx encaminha ao backend.
ARG VITE_API_BASE_URL=
ENV VITE_API_BASE_URL=$VITE_API_BASE_URL
RUN pnpm build

# ---- runtime: Nginx serve o build e faz o proxy de /api
FROM nginx:1.27-alpine
# O Nginx da imagem oficial preenche ${BACKEND_UPSTREAM} no template ao iniciar.
ENV BACKEND_UPSTREAM=http://backend:8080
COPY nginx/default.conf.template /etc/nginx/templates/default.conf.template
COPY --from=build /app/dist /usr/share/nginx/html
EXPOSE 80

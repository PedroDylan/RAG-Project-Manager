# Windows (PowerShell): cria o .env (se faltar) e sobe o ambiente. Use -Seed para criar os dados de demonstração.
param([switch]$Seed)
$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot

if (-not (Get-Command docker -ErrorAction SilentlyContinue)) { throw "Instale o Docker Desktop e abra-o antes." }
docker info *> $null
if ($LASTEXITCODE -ne 0) { throw "O Docker não está em execução. Abra o Docker Desktop." }

if (-not (Test-Path .env)) {
  $bytes = New-Object byte[] 32
  [System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
  $jwt = [Convert]::ToBase64String($bytes)
  (Get-Content .env.example) -replace '^JWT_SECRET_KEY=.*', "JWT_SECRET_KEY=$jwt" | Set-Content .env -Encoding utf8
  Write-Host ".env criado. Para usar a IA, edite RAG_ENABLED=true e GEMINI_API_KEY e rode novamente."
}

docker compose up --build -d
Write-Host "Aguardando o back-end ficar pronto (a primeira vez leva alguns minutos)..."
do { Start-Sleep -Seconds 5; $health = docker compose ps backend --format '{{.Health}}' } until ($health -eq "healthy")

if ($Seed) { docker compose --profile seed run --rm seed }

Write-Host "`nFront:   http://localhost:3000"
Write-Host "Swagger: http://localhost:8080/swagger-ui/index.html"
Write-Host "Admin:   admin@local.dev / Admin123!  (ou o definido no .env)"

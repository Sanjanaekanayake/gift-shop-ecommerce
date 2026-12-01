#!/usr/bin/env bash
# Runs once when the codespace is created.
set -euo pipefail

echo "Enabling pnpm through corepack"
corepack enable 2>/dev/null || sudo env "PATH=$PATH" corepack enable
(cd frontend && pnpm --version && pnpm install --frozen-lockfile)

echo "Downloading backend dependencies"
(cd backend && ./mvnw -B -ntp -q -DskipTests dependency:resolve)

cat <<'TEXT'

Ready. Typical commands:
  cd backend  && ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
  cd frontend && pnpm ng serve admin --host 0.0.0.0     (or: shop)
TEXT

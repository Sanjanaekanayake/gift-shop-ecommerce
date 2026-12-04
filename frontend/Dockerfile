# Frontend images for production (built from the repository root: docker build -f frontend/Dockerfile --target <shop|web> .).
#   shop: the customer site, rendered on the server by Node (port 4000)
#   web:  Nginx with the admin app at /admin, routing / to the shop and /api to the backend

FROM node:24-alpine AS build
ENV COREPACK_ENABLE_DOWNLOAD_PROMPT=0
RUN corepack enable
WORKDIR /build
COPY frontend/package.json frontend/pnpm-lock.yaml frontend/pnpm-workspace.yaml frontend/.npmrc ./
RUN pnpm install --frozen-lockfile
COPY frontend/ ./
RUN pnpm ng build shop && pnpm ng build admin --base-href /admin/

FROM node:24-alpine AS shop
WORKDIR /app
COPY --from=build /build/dist/shop ./dist/shop
USER node
ENV NODE_ENV=production PORT=4000
EXPOSE 4000
HEALTHCHECK --interval=30s --timeout=5s --retries=3 CMD wget -q -O /dev/null http://127.0.0.1:4000/health || exit 1
CMD ["node", "dist/shop/server/server.mjs"]

FROM nginx:1.28-alpine AS web
COPY --from=build /build/dist/admin/browser /usr/share/nginx/admin
# Rendered with the environment (SHOP_DOMAIN) when the container starts.
COPY infrastructure/production/nginx/aachis.conf.template /etc/nginx/templates/aachis.conf.template
RUN rm /etc/nginx/conf.d/default.conf

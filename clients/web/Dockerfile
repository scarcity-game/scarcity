# Build context: the REPO ROOT (see modules.yaml). The client bundles the sprites of
# content/sprites (src/sprites/manifest.ts imports them from ../../../../content/sprites).

# Where base images come from: ECR Public, or CI's GHCR mirror of it (config/docker/README.md, "Base images").
ARG BASE_REGISTRY=public.ecr.aws
FROM ${BASE_REGISTRY}/docker/library/node:24-alpine AS build
WORKDIR /app/clients/web
COPY clients/web/package.json clients/web/package-lock.json ./
RUN npm ci
COPY content/sprites /app/content/sprites
COPY clients/web ./
# Browser tracing (see vite.config.ts): GIT_SHA becomes service.version on
# spans (the context has no .git, so it is "unknown" unless passed), and
# SCARCITY_TRACING=off builds without the OpenTelemetry chunk at all.
ARG GIT_SHA=unknown
ARG SCARCITY_TRACING=on
RUN GIT_SHA="$GIT_SHA" SCARCITY_TRACING="$SCARCITY_TRACING" npm run build

FROM ${BASE_REGISTRY}/nginx/nginx-unprivileged:1.30.6-alpine
# Runs with a read-only root filesystem; /tmp is the only writable path (an
# emptyDir in k8s). See nginx-main.conf.
USER root
# Drop the base image's default pages (index.html, 50x.html) so only our build
# is served.
RUN rm -rf /usr/share/nginx/html/*
# Empty /docker-entrypoint.d so the entrypoint runs no configuration scripts
# (it logs "No files found ... skipping configuration" and execs nginx). None
# of them is needed, and three of them write under /etc/nginx:
# - 10-listen-on-ipv6-by-default.sh would add `listen [::]:8080` to
#   conf.d/default.conf. It already skipped ours (the COPY'd file is
#   root-owned, so uid 101 "can not modify" it; its checksum doesn't match the
#   packaged one either), so we listen on IPv4 8080 only, unchanged.
# - 15-local-resolvers.envsh only exports NGINX_LOCAL_RESOLVERS for templates.
# - 20-envsubst-on-templates.sh renders /etc/nginx/templates; we have none.
# - 30-tune-worker-processes.sh rewrites worker_processes in nginx.conf; we
#   set it statically instead.
# The base image's ENTRYPOINT/CMD stay as they are.
RUN rm -f /docker-entrypoint.d/*
USER 101
COPY clients/web/nginx-main.conf /etc/nginx/nginx.conf
COPY clients/web/nginx.conf /etc/nginx/conf.d/default.conf
COPY clients/web/security-headers.conf /etc/nginx/security-headers.conf
COPY --from=build /app/clients/web/dist /usr/share/nginx/html
EXPOSE 8080

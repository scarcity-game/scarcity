import { execFileSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';
import react from '@vitejs/plugin-react';
import type { Plugin, ProxyOptions, ServerOptions } from 'vite';
import { defineConfig } from 'vitest/config';
import { buildNames } from './src/build/buildNames';

// In dev, /api is proxied to a locally running service (the auth service by
// default). Override with SCARCITY_API_TARGET, e.g. http://localhost:8081.
// In production the Gateway routes /api/* to the services, not to nginx.
const apiTarget = process.env.SCARCITY_API_TARGET ?? 'http://localhost:8080';

// /api/world, /api/chat and /api/subscriptions (WebSocket) can be proxied to
// their own local services; the generic /api proxy (auth) comes after them.
// Override with VITE_WORLD_PROXY, VITE_CHAT_PROXY and VITE_SUBSCRIPTIONS_PROXY.
const worldTarget = process.env.VITE_WORLD_PROXY ?? 'http://localhost:8080';
const chatTarget = process.env.VITE_CHAT_PROXY ?? 'http://localhost:8080';
const subscriptionsTarget = process.env.VITE_SUBSCRIPTIONS_PROXY ?? 'http://localhost:8080';

type TracingMode = 'on' | 'off' | 'console';

// Browser tracing (src/tracing/). Everything here is read once, at build (or
// dev-server start) time, and baked into the bundle as constants.
//
// SCARCITY_TRACING: on | off | console. Defaults to `on` for `vite build` and
// `off` for `vite` (dev) and Vitest. `off` drops the OpenTelemetry chunk from
// the build entirely. `console` logs spans to the browser console instead of
// exporting them. An empty value counts as unset.
function tracingMode(command: 'build' | 'serve', mode: string): TracingMode {
  const value = process.env.SCARCITY_TRACING?.trim().toLowerCase();
  if (!value) return command === 'build' && mode !== 'test' ? 'on' : 'off';
  if (value === 'on' || value === 'off' || value === 'console') return value;
  throw new Error(`SCARCITY_TRACING must be on, off or console (got '${value}')`);
}

// The version the header shows, and service.version on browser spans: GIT_SHA (the Docker build arg), else the
// local checkout's short sha, else "unknown". The Docker context has no .git,
// so the image build relies on the build arg.
function gitSha(): string {
  const fromEnv = process.env.GIT_SHA?.trim();
  if (fromEnv && fromEnv !== 'unknown') return sanitizeVersion(fromEnv);
  try {
    const sha = execFileSync('git', ['rev-parse', '--short', 'HEAD'], {
      encoding: 'utf8',
      stdio: ['ignore', 'pipe', 'ignore'],
      timeout: 5000,
    });
    return sanitizeVersion(sha.trim());
  } catch {
    return 'unknown';
  }
}

function sanitizeVersion(value: string): string {
  return /^[0-9A-Za-z._-]{1,64}$/.test(value) ? value : 'unknown';
}

// Vitest resolves modules with Node's conditions, even for jsdom tests. Make
// the jsdom (client) environment resolve like the browser build does, so the
// OpenTelemetry packages' `#platform` imports pick their browser code (a fetch
// exporter, not an http.request one). Only modules Vite loads are affected:
// our sources and the deps inlined in test.server.deps below.
function browserConditionsForTests(): Plugin {
  return {
    name: 'scarcity:browser-conditions-for-tests',
    enforce: 'post',
    configEnvironment(name, environment) {
      if (name !== 'client') return;
      const conditions = environment.resolve?.conditions ?? [];
      environment.resolve = {
        ...environment.resolve,
        conditions: [...conditions.filter((condition) => condition !== 'node'), 'browser'],
      };
    },
  };
}

// Dev only: proxy /otlp/... to a local collector, rewriting /otlp/x to /x
// like the Gateway does (e.g. http://localhost:4318). Unset: no proxy.
function otlpProxy(otlpTarget: string | undefined): Record<string, ProxyOptions> {
  if (!otlpTarget) return {};
  return {
    '^/otlp(/|$)': {
      target: otlpTarget,
      changeOrigin: true,
      rewrite: (path: string) => path.replace(/^\/otlp/, '') || '/',
    },
  };
}

function serviceProxies(): Record<string, ProxyOptions> {
  return {
    '^/api/world(/|\\?|$)': {
      target: worldTarget,
      changeOrigin: true,
    },
    '^/api/chat(/|\\?|$)': {
      target: chatTarget,
      changeOrigin: true,
    },
    '^/api/subscriptions(/|\\?|$)': {
      target: subscriptionsTarget,
      changeOrigin: true,
      ws: true,
    },
  };
}

function devServer(otlpTarget: string | undefined): ServerOptions {
  return {
    // Not 8080: that is where the services listen locally.
    port: 5173,
    strictPort: true,
    // The sprites are read from content/sprites (src/sprites/manifest.ts), outside this module.
    fs: { allow: [fileURLToPath(new URL('../..', import.meta.url))] },
    proxy: {
      ...serviceProxies(),
      // Regex key (tested against path + query): /api, /api/..., /api?..., not /apiary.
      '^/api(/|\\?|$)': {
        target: apiTarget,
        changeOrigin: true,
      },
      ...otlpProxy(otlpTarget),
    },
  };
}

const testConfig = {
  environment: 'jsdom',
  // The first test of a file pays the module cold start, which can top 5 s on a loaded machine.
  testTimeout: 20000,
  setupFiles: ['./src/test/setup.ts'],
  include: ['src/**/*.test.{ts,tsx}'],
  server: {
    deps: {
      // Load OpenTelemetry through Vite, not Node's own loader, so
      // browserConditionsForTests() applies to it.
      inline: [/[\\/]@opentelemetry[\\/]/],
    },
  },
};

export default defineConfig(({ command, mode }) => {
  const tracing = tracingMode(command, mode);
  // Where spans are POSTed (OTLP/HTTP JSON). Same origin in production: the
  // Gateway routes /otlp/... to the collector.
  const otlpUrl = process.env.SCARCITY_OTLP_URL?.trim() || '/otlp/v1/traces';
  return {
    plugins: [react(), ...(mode === 'test' ? [browserConditionsForTests()] : [])],
    define: {
      __SCARCITY_TRACING__: JSON.stringify(tracing),
      __SCARCITY_OTLP_URL__: JSON.stringify(otlpUrl),
      __SCARCITY_VERSION__: JSON.stringify(gitSha()),
    },
    // Every built file is named with the git sha and a content hash (src/build/buildNames.ts).
    build: { rollupOptions: { output: buildNames(gitSha()) } },
    server: devServer(process.env.SCARCITY_OTLP_TARGET?.trim()),
    test: testConfig,
  };
});

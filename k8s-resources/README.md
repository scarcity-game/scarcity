# k8s-resources

Every Kubernetes object for Scarcity, in namespace **`scarcity`** on the glowbox cluster,
served at **https://scarcity.pessimistic-it.com**. `platform/` holds the routes, Postgres
and its backup; each module with `deploy: true` in `modules.yaml` has its own directory.

A push to `main` that passes CI applies this directory, even when no module changed. Changed
modules get this commit's image; the others keep the image the cluster is running. The steps
are in `.github/workflows/ci.yaml`.

## Registering a module that needs a deployment

1. **Dockerfile.** Add one to the module. The container listens on **8080** and runs as
   non-root. Spring services serve actuator (health and `/actuator/prometheus`) on management
   port **8081**; others serve `/health` on 8080.
   - Probes point at the container port named `metrics` (8081) for Spring.
   - **Metrics:** name the port `metrics` and set the pod-template annotation
     `prometheus.io/path: /actuator/prometheus`. Prometheus job `app-pods` scrapes it. Keep
     8081 out of the Service.
   - **Tracing:** copy the tracing variables from `auth/deployment.yaml`. Leave the OTLP
     endpoint unset to turn export off, never empty. Logs go to stdout as JSON with a
     `traceId` field; Alloy ships them to Loki.
2. **modules.yaml.** Add an entry with `deploy: true`, `dockerfile`, `context` and
   `image: ghcr.io/scarcity-game/scarcity-<name>`.
3. **`k8s-resources/<name>/`.** Add `kustomization.yaml`, `deployment.yaml` and, if anything
   calls the module, `service.yaml`. Copy `world/` as a template. Rules:
   - The Deployment and Service are both named `<name>`, labelled `app: <name>`.
   - The container image is the literal placeholder `<name>-image`. CI replaces it.
   - Set `resources.requests` **and** `resources.limits` on every container. A Java service
     gets at least `2000m` CPU and `1792Mi` memory as its limits: below either one the JVM
     picks SerialGC, which grows the heap to its cap and keeps it; at or above both it picks
     G1. Its requests are what it uses. `auth`, mostly idle, and `tasks`, a short run, have
     smaller limits on purpose.
   - Set `enableServiceLinks: false`.
   - Set `imagePullSecrets: [{name: ghcr-example-image-pull-secret}]` on each Deployment, not on
     the default ServiceAccount: ghcr packages are private. The k8s agent owns and renews that
     shared credential, so don't copy, recreate or manage it from this repo.
   - Leave `metadata.namespace` out; the root kustomization sets it.
4. **Root `kustomization.yaml`.** Add `<name>` under `resources:` and an `images:` entry for
   `<name>-image`.
5. **Public route (optional).** If the module serves a public API, add a
   `PathPrefix: /api/<name>` rule to `platform/httproute.yaml`. WebSocket rules need
   `timeouts: {request: 0s}`. A route that needs its own `BackendTrafficPolicy` (rate limit,
   hashing) is its own HTTPRoute, and its prefix is removed from `scarcity` in the same change:
   when two routes share a match, the oldest wins.
6. **Secrets (optional).** Ask the root agent, which asks the k8s agent to create them by hand.
   Reference them with `secretKeyRef` or a secret volume. Never commit secret values; the repo is
   public.
7. **Database (optional).** Use `postgres-service:5432`, database `scarcity`, credentials from
   `postgres-secrets`, and a schema named after your module, managed with Flyway.

### Removing a module
Delete what registered it, above, and name its objects in the step `delete removed modules` of
`.github/workflows/ci.yaml`: `kubectl apply` never deletes. Its API key and other secrets are the k8s
agent's to remove.

### A scheduled job instead of a Deployment
A module that runs on a schedule and exits (`services/tasks`) has a CronJob named `<name>` in
`cronjob.yaml` and `workload: cronjob` in `modules.yaml`. CI pins its image the same way and
waits for no rollout: the next run uses the new image. The rules above hold, except the ports,
probes and Service: it serves nothing.

### Hard constraints
- The deploy service account (`scarcity:github-actions`) is namespace-scoped. Kustomize output
  must not include a Namespace, ClusterRole, ClusterRoleBinding, CRD or StorageClass, or the
  apply fails.
- Don't use, overwrite or prune the pre-existing `roll` Deployment and Service.
- Reference `ghcr-example-image-pull-secret` but never define, overwrite or prune it.
- The deploy kubeconfig is the `KUBE_CONFIG` secret on the GitHub **environment** `production`,
  not a repo secret. Only `main` may deploy to that environment. It can read every secret in the
  namespace, so only the `deploy` job uses it. Never use `pull_request_target`, and never check
  out PR code in a job that has the secret.

## Checking a change
On a pull request, CI's `k8s-diff` job comments the diff between the rendered manifests of the
merge base and the PR head. It is static on purpose: PR code never gets cluster credentials. So
it doesn't show drift between the cluster and `main`, nor image pins. A broken render blocks
merging.

Locally, with the cluster's kubeconfig in `.secrets/` (git ignored):

```bash
cd k8s-resources
kubectl kustomize .
kubectl --kubeconfig ../.secrets/scarcity.kubeconfig apply --dry-run=server -k .
```

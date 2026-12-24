# config/docker: the shared Maven dependency stage

Every Java service's Dockerfile starts with the same stage, `deps`, which fills the local Maven
repository from the poms alone. Because it is identical everywhere, BuildKit shares its layer: CI
builds it once, before the images, and a changed pom asks Maven Central once, not once per image
(which it answers with 429).

## Changing it
- `maven-deps.Dockerfile` is the source: the block between `# >>> maven-deps` and
  `# <<< maven-deps`. Edit it there, never in a service's Dockerfile, then copy it into each:

  ```sh
  config/docker/maven-deps.py --write
  ```

- **A new Java module** adds its `COPY <module>/pom.xml <module>/` line to the source block
  (Maven needs every module of the root pom to read the reactor, even with `-pl`/`-am`), then
  `--write`. A new Java service's Dockerfile starts with an empty pair of marker lines, which
  `--write` fills.
- **A service that gains a module dependency**, direct or transitive, adds its
  `COPY <module>/src <module>/src` line to its own Dockerfile. Maven builds a module whose `src`
  is missing as an empty jar, so the image builds and then fails when it runs.
- `config/docker/maven-deps.py` with no arguments checks all of this; CI's `plan` job runs it.

## Base images
CI pulls base images only from our GHCR mirror: Docker Hub refuses GitHub's runners at times, and
ECR Public rate-limits them.
- **The mirror:** `.github/workflows/mirror-images.yaml` copies each image in its `IMAGES` list to
  `ghcr.io/scarcity-game/mirror/<its path without the registry host>`, weekly and when the list
  changes. Its packages are private: a job that pulls one logs in to GHCR with `packages: read`.
- **Who reads it:** Dockerfiles and the acceptance stack take `BASE_REGISTRY`, which defaults to
  `public.ecr.aws`, so a local build needs no login; CI sets it to the mirror. Testcontainers keeps
  the plain image name in code, and CI sets `TESTCONTAINERS_HUB_IMAGE_NAME_PREFIX`.
- **A new base image** is a line in the mirror workflow's `IMAGES`, named in Dockerfiles through
  `${BASE_REGISTRY}`.

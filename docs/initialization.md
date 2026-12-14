# Project initialization

Initialization created the technical foundation required for later AI capabilities. It is not a
numbered AI feature step; it prepares a consistent environment for those steps.

## Delivered foundation

- Java 25 and the Gradle Wrapper;
- Spring Boot and Spring AI dependencies;
- a multi-stage `Dockerfile` that builds, tests, and packages the API;
- Docker Compose services for `ollama`, `ollama-init`, and `app`;
- persistent model storage in the `ollama-data` volume;
- healthchecks and ordered container startup;
- `make up`, `make down`, `make logs`, and `make ps` commands.

## Why it exists

Developers can run the complete application without installing Java, Gradle, Ollama, or Qwen on the
host. The same Gradle Wrapper is used locally and in the image build, reducing environment drift.

## Result

The outcome was an executable and reproducible application shell. Step 1 added the working chat
flow; Step 2 added controlled prompt composition.

See [Docker setup and runtime](docker.md) for startup and verification commands.

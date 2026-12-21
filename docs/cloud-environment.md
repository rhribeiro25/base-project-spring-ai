# Cloud environment

These instructions apply only to the project cloud workspace. They are not required for a normal
local Docker installation.

## Gradle

Activate Java 25 and the workspace proxy configuration before running Gradle:

```bash
source /workspace/.setup/activate-java25.sh
cd /workspace/base-project-spring-ai
./gradlew build --no-daemon --max-workers=2
```

## Docker Compose

The workspace helper creates an external Compose override for its proxy and Java truststore:

```bash
source /workspace/.setup/activate-java25.sh
python /workspace/.setup/prepare-compose-cloud.py
docker compose -f docker-compose.yml -f /workspace/.setup/compose-cloud.yml \
  up --build -d --wait --wait-timeout 600
```

Java options and the truststore are passed as temporary BuildKit secrets and are not included in
the final image. The cloud uses Docker's `vfs` storage driver, which can require additional disk
space because layers are copied for each container.

Allow `registry.ollama.ai` in the workspace network policy before downloading a model. Any
additional CDN destinations must be confirmed from the actual download request.

Step 6 also pulls the digest-pinned `pgvector/pgvector` image from Docker Hub. Ensure Docker Hub is
allowed by the workspace policy and provide enough persistent disk for both `ollama-data` and
`postgres-data`. Treat the default PostgreSQL credentials as local-development values; cloud
deployments must inject managed secrets.

Step 8 adds no container or public port. MCP uses the application's existing HTTP listener at
`/mcp`. The optional Inspector CLI requires Node.js and npm registry access; the automated Java SDK
wire test does not.

Cloud network configuration stays outside the repository and uses the system truststore so TLS
verification remains enabled. Each task already receives an isolated checkout; additional
worktrees are unnecessary.

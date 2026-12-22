# MCP Inspector

MCP Inspector provides an interactive web UI and a scriptable CLI for exercising the application's
Streamable HTTP MCP endpoint. The repository pins Inspector `2.20.0` and supplies a read-only server
configuration in [`mcp-inspector.json`](../mcp-inspector.json), so the web UI and CLI use the same
connection settings.

## Prerequisites

- the application is healthy at `http://localhost:8080`;
- Node.js `22.23.4`, `24.22.1`, or `26.12.1` and later on the corresponding release line;
- npm/npx and Internet access the first time the pinned Inspector package is downloaded.

Start the application first:

```bash
make up
```

The checked-in configuration connects to `http://localhost:8080/mcp` with Streamable HTTP. It uses
the legacy protocol era supported by the Spring AI-managed MCP Java SDK and contains no credentials
or local secrets. Inspector opens it as a read-only session and does not rewrite the file.

## Interactive web UI

Launch Inspector:

```bash
make inspector
```

Keep that process running and open the tokenized URL printed in the terminal. The default address
is `http://localhost:6274`. Select `base-project-spring-ai`, connect, and use the **Tools** view to:

1. list the advertised tools and inspect their input/output schemas and safety hints;
2. call `calculate_arithmetic` with `left`, `operation`, and `right`;
3. call `get_current_date` with an IANA zone such as `Europe/Dublin`;
4. inspect the JSON-RPC request, response, structured content, and error result.

Stop Inspector with `Ctrl+C`. The launcher binds to loopback by default; do not expose its web port
to a public network. The Inspector backend can launch processes and its page contains the session
API token.

## Repeatable CLI checks

List all tools:

```bash
make inspector-tools
```

Call both tools with known inputs:

```bash
make inspector-calculator
make inspector-date
```

The calculator command should return a successful result containing `50`. The date result depends
on the current date in `Europe/Dublin`. All commands emit JSON and return a non-zero exit status if
the server is unreachable, initialization fails, or a tool returns an MCP error result.

To check schema portability as well as discovery, run:

```bash
npx --yes @modelcontextprotocol/inspector@2.20.0 --cli \
  --config ./mcp-inspector.json --server base-project-spring-ai \
  --method tools/list --strict --format json
```

Use `--tool-args-json` for ad-hoc calls so values retain their intended JSON types:

```bash
npx --yes @modelcontextprotocol/inspector@2.20.0 --cli \
  --config ./mcp-inspector.json --server base-project-spring-ai \
  --method tools/call --tool-name calculate_arithmetic \
  --tool-args-json '{"left":9,"operation":"DIVIDE","right":3}' --format json
```

## Configuration overrides

The Make targets expose three overridable variables:

| Variable | Default | Purpose |
| --- | --- | --- |
| `MCP_INSPECTOR_VERSION` | `2.20.0` | Inspector npm package version |
| `MCP_INSPECTOR_CONFIG` | repository `mcp-inspector.json` | Read-only Inspector session file |
| `MCP_INSPECTOR_SERVER` | `base-project-spring-ai` | Server entry selected by CLI targets |

For example, to test a copy of the configuration with a different endpoint:

```bash
cp mcp-inspector.json /tmp/base-project-mcp-inspector.json
# Edit only the temporary file's URL, then run:
make inspector MCP_INSPECTOR_CONFIG=/tmp/base-project-mcp-inspector.json
```

Do not commit bearer tokens or other secrets to `mcp-inspector.json`. For an authenticated endpoint,
keep credentials outside the repository and pass a temporary `--header 'Authorization: Bearer …'`
for CLI checks, or use Inspector's secret storage for the web session.

## Troubleshooting

| Symptom | Check |
| --- | --- |
| `ECONNREFUSED` or unreachable exit status | Run `make ps`, then verify `http://localhost:8080/actuator/health` |
| `404` for `/mcp` | Confirm the app was rebuilt from the MCP-enabled branch and that the configured URL ends in `/mcp` |
| Initialization succeeds but tools are missing | Check app startup warnings and run `make inspector-tools` to inspect the raw list |
| Inspector refuses to start | Verify `node --version` satisfies the prerequisite and that port `6274` is free |
| Tool call returns `isError: true` | Read the tool's error content; correct semantic inputs such as division by zero or an invalid zone |

The Inspector complements the automated MCP Java SDK integration tests. It verifies the real local
runtime and gives a protocol-level debugging view, but it does not replace deterministic tests or
measure how reliably an LLM selects a tool.

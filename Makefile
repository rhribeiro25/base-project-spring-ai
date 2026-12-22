COMPOSE ?= docker compose
WAIT_TIMEOUT ?= 600
MCP_INSPECTOR_VERSION ?= 2.20.0
MCP_INSPECTOR_CONFIG ?= $(CURDIR)/mcp-inspector.json
MCP_INSPECTOR_SERVER ?= base-project-spring-ai
MCP_INSPECTOR = npx --yes @modelcontextprotocol/inspector@$(MCP_INSPECTOR_VERSION)

.PHONY: up down logs ps inspector inspector-tools inspector-calculator inspector-date

up:
	$(COMPOSE) up -d --wait --wait-timeout $(WAIT_TIMEOUT) postgres ollama
	$(COMPOSE) run --rm ollama-init
	$(COMPOSE) build app
	$(COMPOSE) up -d --no-deps --force-recreate --wait --wait-timeout $(WAIT_TIMEOUT) app

down:
	$(COMPOSE) down

logs:
	$(COMPOSE) logs -f app

ps:
	$(COMPOSE) ps -a

inspector:
	$(MCP_INSPECTOR) --web --config "$(MCP_INSPECTOR_CONFIG)"

inspector-tools:
	$(MCP_INSPECTOR) --cli --config "$(MCP_INSPECTOR_CONFIG)" --server "$(MCP_INSPECTOR_SERVER)" \
		--method tools/list --format json

inspector-calculator:
	$(MCP_INSPECTOR) --cli --config "$(MCP_INSPECTOR_CONFIG)" --server "$(MCP_INSPECTOR_SERVER)" \
		--method tools/call --tool-name calculate_arithmetic \
		--tool-args-json '{"left":12.5,"operation":"MULTIPLY","right":4}' --format json

inspector-date:
	$(MCP_INSPECTOR) --cli --config "$(MCP_INSPECTOR_CONFIG)" --server "$(MCP_INSPECTOR_SERVER)" \
		--method tools/call --tool-name get_current_date \
		--tool-args-json '{"zoneId":"Europe/Dublin"}' --format json

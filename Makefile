COMPOSE ?= docker compose
WAIT_TIMEOUT ?= 600

.PHONY: up down logs ps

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

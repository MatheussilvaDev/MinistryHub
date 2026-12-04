# MinistryHub

Sistema web para gestão de ministérios: integrantes, funções, repertório e escalas. Em desenvolvimento (MVP 1).

> A API ainda não tem autenticação (o login vem depois do MVP 1). Não a exponha na internet sem uma proteção na frente.

## Requisitos

- Java 21
- Docker (para o banco e para os testes)

## Rodando localmente

```bash
cp .env.example .env      # opcional: ajuste credenciais e portas
docker compose up -d      # sobe o PostgreSQL 17
./mvnw spring-boot:run    # sobe a aplicação e aplica as migrations do Flyway
```

Ou tudo em containers:

```bash
docker compose --profile app up --build
```

- Health check: http://localhost:8080/actuator/health
- Swagger UI: http://localhost:8080/swagger-ui.html

## Testes

```bash
./mvnw verify
```

Os testes de integração usam Testcontainers e precisam do Docker rodando.

## Documentação

- [Decisões de projeto](docs/decisoes.md)
- [PRD do MVP 1](docs/prd/mvp1-ministryhub.md)
- [Specs por etapa](docs/specs/)
- [ADRs](docs/adr/)
- [CLAUDE.md](CLAUDE.md): convenções e regras do código

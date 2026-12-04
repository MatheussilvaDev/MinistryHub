# Spec — Etapa 1: Base do projeto

> Status: **entregue** no [PR #3](https://github.com/matheussilvadev/ministryhub/pull/3), mergeado em 04/12/2026. Decisões: grupo 1 (aprovado em 03/12/2026).
> Branch: `claude/project-thread-624rz9` · Um PR, revisado pelo Matheus antes do merge.

## Objetivo

Substituir o protótipo por uma base limpa, organizada por feature, com Docker, Flyway, erros padronizados, testes de integração e CI funcionando. Nenhuma regra de negócio ainda.

O protótipo fica preservado na tag `v0-prototipo`.

## Fora do escopo

Multi-tenancy (etapa 2), entidades de domínio (etapas 3 a 5), login.

## Entregas

### 1. Limpeza do protótipo

- Remover: `FuncaoMinisterio`, `model/*`, `controller/*`, `service/*`, `repository/*`, `dto/*`, `mapper/*`, `UsuarioServiceTest`, `HELP.md`.
- Aproveitar, corrigidos: `ProblemType` e `GlobalExceptionHandler` (ver item 5).
- Remover Lombok, MapStruct e a configuração de annotation processors do `pom.xml`.

### 2. Estrutura de pacotes

```
com.mathdev.ministryhub
├── MinistryhubApplication
├── shared
│   ├── api          (handler de erros, ProblemType)
│   ├── domain       (exceções de negócio base, entidade base de auditoria)
│   └── infra        (configurações comuns)
├── ministerio       (etapa 3)  ─┐
├── funcao           (etapa 4)   ├─ cada um com api / application / domain / infra
└── ministeriado     (etapa 5)  ─┘
```

Nomes de domínio em português sem acento; termos técnicos em inglês (`Controller`, `Service`, `Repository`, `Request`, `Response`).

### 3. Dependências (`pom.xml`)

- Parent `spring-boot-starter-parent` 4.1.x (manter a versão estável mais recente da linha 4.1).
- `spring-boot-starter-webmvc`, `spring-boot-starter-data-jpa`, `spring-boot-starter-validation`, `spring-boot-starter-actuator` (só `health`).
- `spring-boot-starter-flyway` (ou `flyway-core` + `flyway-database-postgresql`, conforme o Boot 4 organizar).
- `postgresql` (runtime).
- `springdoc-openapi-starter-webmvc-ui` na versão compatível com Boot 4.
- Testes: `spring-boot-starter-test` (e os starters de teste do Boot 4 necessários), `spring-boot-testcontainers`, `testcontainers` `postgresql` e `junit-jupiter`.
- Conferir as versões no momento da execução e registrar no PR.

### 4. Banco e Flyway

- `spring.jpa.hibernate.ddl-auto=validate`, `spring.jpa.open-in-view=false`.
- `V1__extensoes.sql`: `CREATE EXTENSION IF NOT EXISTS unaccent;` (usada na busca da etapa 5).
- Convenções de migration: `V<n>__<descricao_snake_case>.sql`; nunca editar uma migration já mergeada.
- Colunas de auditoria em toda tabela: `criado_em timestamptz not null`, `atualizado_em timestamptz not null`.
- Ids `bigint generated always as identity`.
- Classe base `EntidadeAuditavel` (`@MappedSuperclass`) com `criadoEm` e `atualizadoEm` preenchidos por `@PrePersist`/`@PreUpdate` (ou `@CreationTimestamp`/`@UpdateTimestamp`). Usar `Instant`.

### 5. Erros (`ProblemDetail`)

Corrigir o bug atual: `toProblem` usa `NOT_FOUND.status` para todos os tipos.

| Tipo (`urn:ministryhub:problem:...`) | Status | Uso |
|---|---|---|
| `validacao` | 400 | Bean Validation; propriedade `errors` com `{campo: mensagem}` |
| `requisicao-invalida` | 400 | corpo ilegível, parâmetro com tipo errado, cabeçalho ausente |
| `nao-encontrado` | 404 | recurso inexistente |
| `conflito` | 409 | violação de regra de negócio ou unicidade |
| `erro-interno` | 500 | qualquer exceção não tratada (sem stack trace na resposta; logar) |

- Exceções de domínio: `RecursoNaoEncontradoException`, `RegraNegocioException` (409). Mensagens em português.
- `DataIntegrityViolationException` de constraint única vira 409 (rede de segurança; o normal é a regra checar antes).
- O handler estende `ResponseEntityExceptionHandler` e é `@RestControllerAdvice`.
- `instance` preenchido com o path da requisição.

### 6. Configuração e Docker

- `application.yml` com valores lidos de variáveis de ambiente e defaults para desenvolvimento local:
  `DB_URL` (default `jdbc:postgresql://localhost:5432/ministryhub`), `DB_USER`, `DB_PASSWORD`.
- `.env.example` com as variáveis; `.env` no `.gitignore`.
- `docker-compose.yml`:
  - serviço `postgres` (imagem `postgres:17`), com healthcheck e volume; credenciais do `.env`;
  - serviço `app` no profile `app` (`docker compose --profile app up`), com `depends_on` condicionado ao healthcheck.
- `Dockerfile` multi-stage usando o Maven Wrapper, com cache de dependências (`dependency:go-offline`), usuário não-root na imagem final.
- Prefixo global `/api/v1` para os controllers da aplicação (via `PathMatchConfigurer` ou constante usada nos `@RequestMapping`).
- Swagger UI em `/swagger-ui.html`.

### 7. Testes

- `AbstractIntegrationTest` com Testcontainers (`@ServiceConnection`, container PostgreSQL 17 reutilizado entre classes).
- `MinistryhubApplicationTests.contextLoads` passando com Flyway aplicado.
- Teste do handler de erros com um controller só de teste, cobrindo 400 (validação), 404, 409 e 500, verificando `type`, `title`, `status` e `errors`.

### 8. CI

`.github/workflows/ci.yml`: em `push` para `main` e em `pull_request`, Java 21 (Temurin), cache do Maven, `./mvnw -B verify`. Testcontainers roda no runner `ubuntu-latest`.

### 9. `CLAUDE.md`

Na raiz, com: objetivo do projeto, stack, estrutura de pacotes, convenções de nome, regras (sem Lombok/MapStruct, DTOs como records, controllers nunca expõem entidades, enums como `STRING`, migrations imutáveis, teste de isolamento obrigatório para entidade por ministério), como rodar e testar, e o fluxo "uma etapa por PR".

### 10. README (mínimo)

Como subir o banco, rodar a aplicação e os testes. A versão completa vem na etapa 8.

## Critérios de aceite

- [x] `./mvnw verify` passa localmente e no CI.
- [x] `docker compose up -d` sobe o Postgres; a aplicação inicia e aplica as migrations.
- [x] `docker compose --profile app up --build` sobe banco e aplicação; `/actuator/health` responde `UP`.
- [x] Nenhum resquício de Lombok, MapStruct, `Usuario`, `Integrante` ou `ddl-auto=update`.
- [x] Respostas de erro seguem a tabela do item 5, com o status correto em cada tipo.
- [x] Nenhuma credencial fixa em arquivo versionado além dos defaults de desenvolvimento.

# Spec — Etapa 2: Multi-tenancy

> Status: **entregue** no [PR #4](https://github.com/matheussilvadev/ministryhub/pull/4), mergeado em 04/12/2026. Decisões: seção 5 do documento de decisões + grupo 2 (aprovado em 03/12/2026).
> Branch: `claude/project-thread-h92ntw` · Depende da etapa 1.

## Objetivo

Garantir que toda entidade marcada como "por ministério" seja filtrada automaticamente pelo ministério da requisição, sem depender de cada consulta lembrar de filtrar, e provar isso com um teste de isolamento.

## Modelo

- **Banco único, schema compartilhado, coluna `ministerio_id`** (`bigint not null`) nas tabelas por ministério.
- O **tenant é o ministério**; o identificador é o `id` (`Long`) do `Ministerio`.
- Hibernate 7: atributo `@TenantId Long ministerioId` nas entidades por ministério e um `CurrentTenantIdentifierResolver<Long>`.
- Até existir login, o tenant vem do cabeçalho **`X-Ministerio-Id`**. Com o JWT, só o resolver (ou o filtro que alimenta o contexto) muda.

## Componentes

| Componente | Pacote | Responsabilidade |
|---|---|---|
| `TenantContext` | `shared.tenant` | Guarda o ministério da requisição atual (`ThreadLocal<Long>`), com `definir`, `atual` (Optional) e `limpar`. |
| `TenantFilter` (`OncePerRequestFilter`) | `shared.tenant` | Lê `X-Ministerio-Id`, valida e popula o `TenantContext`; limpa no `finally`. |
| `MinisterioTenantResolver` | `shared.tenant` | Implementa `CurrentTenantIdentifierResolver<Long>`; devolve o tenant do contexto ou o **sentinela** `-1L`. `validateExistingCurrentSessions() = true`. `isRoot` sempre `false`. |
| Registro no Hibernate | `shared.tenant` | `HibernatePropertiesCustomizer` registrando o resolver em `hibernate.tenant_identifier_resolver`. |
| `RotasGlobais` | `shared.tenant` | Lista explícita das rotas que **não** exigem o cabeçalho. |

## Regras

1. **Rotas por ministério**: todas sob `/api/v1/**`, exceto as globais.
2. **Rotas globais** (não exigem cabeçalho): `/api/v1/ministerios/**`, `/swagger-ui/**`, `/v3/api-docs/**`, `/actuator/health`.
3. Em rota por ministério:
   - cabeçalho ausente → **400** `requisicao-invalida`, detalhe "Cabeçalho X-Ministerio-Id é obrigatório.";
   - cabeçalho não numérico ou ≤ 0 → **400** `requisicao-invalida`;
   - ministério inexistente → **404** (a verificação entra na etapa 3, quando a tabela `ministerio` existir; aqui deixar a porta `MinisterioAcessoVerificador` com implementação que aceita tudo).
4. Em rota global, o cabeçalho é ignorado e o resolver devolve o sentinela. Assim, **se uma rota global tocar uma entidade por ministério por engano, não vem nenhuma linha** (fechado por padrão).
5. O modo "root" do Hibernate (enxergar todos os tenants) **não é usado**.
6. O `ministerio_id` nunca vem do corpo da requisição nem aparece nos DTOs de entrada; o Hibernate preenche ao persistir.
7. Os erros do filtro passam pelo mesmo formato `ProblemDetail` da etapa 1 (o filtro escreve a resposta usando um componente compartilhado, ou delega ao `HandlerExceptionResolver`).

## Teste de isolamento (obrigatório)

Como `Funcao` só chega na etapa 4, a etapa usa uma **entidade só de teste**:

- `src/test/java/.../tenant/support/NotaTeste` com `@TenantId ministerioId`, `id`, `texto`.
- Migration de teste em `src/test/resources/db/migration-test/V900__nota_teste.sql`, incluída via `spring.flyway.locations` só no perfil de teste.
- Controller de teste `/api/v1/test/notas` (GET por id, GET lista, POST, PUT).

Casos (Testcontainers + MockMvc/RestTestClient):

1. Ministério A cria nota; ministério B **não lista** a nota.
2. B faz GET por id da nota de A → **404**.
3. B tenta PUT na nota de A → **404**, e a nota continua inalterada.
4. Requisição sem cabeçalho em rota por ministério → **400**.
5. Cabeçalho `abc` → **400**.
6. Rota global sem cabeçalho → não é bloqueada pelo filtro.
7. Consulta a `NotaTeste` sem tenant no contexto (chamando o repositório fora de requisição) → lista vazia.
8. `TenantContext` é limpo ao fim da requisição (nenhum vazamento entre requisições na mesma thread).

Unitários: `TenantFilter` (parsing e respostas), `MinisterioTenantResolver` (sentinela).

## ADR

Escrever `docs/adr/0002-multi-tenancy-coluna-ministerio-id.md`: contexto, opções (banco por ministério, schema por ministério, coluna), decisão, consequências, e por que fechar por padrão com sentinela em vez do modo root.

## Critérios de aceite

- [x] Os 8 casos do teste de isolamento passam no CI.
- [x] Nenhum DTO de entrada aceita `ministerioId`.
- [x] `CLAUDE.md` atualizado: "toda entidade por ministério usa `@TenantId` e ganha teste de isolamento".
- [x] ADR 0002 escrito.

# Spec — Etapa 3: Ministério

> Status: **entregue** no [PR #5](https://github.com/matheussilvadev/ministryhub/pull/5), mergeado em 04/12/2026. Decisões: seções 6 e 8 do documento de decisões + grupo 2 (aprovado em 03/12/2026).
> Branch: `claude/project-thread-vabmf7` · Depende das etapas 1 e 2.

## Objetivo

Cadastrar ministérios (o tenant) e ligar a validação de existência e de status ao filtro de tenant.

## Modelo

`Ministerio` — escopo **global** (não tem `@TenantId`).

| Campo | Tipo | Regras |
|---|---|---|
| `id` | `Long` | identity |
| `nome` | `String` | obrigatório, `trim`, 2 a 120 caracteres. **Não é único.** |
| `status` | `StatusMinisterio` (`ATIVO`, `INATIVO`) | gravado como `STRING`; nasce `ATIVO` |
| `criadoEm`, `atualizadoEm` | `Instant` | auditoria (etapa 1) |

Migration `V2__ministerio.sql`. Tabela `ministerio`, `check (status in ('ATIVO','INATIVO'))`.

Métodos de domínio: `Ministerio.criar(nome)`, `renomear(nome)`, `ativar()`, `inativar()`, `isAtivo()`. Sem setters públicos.

## Endpoints (rotas globais)

| Método e rota | Corpo | Sucesso | Erros |
|---|---|---|---|
| `POST /api/v1/ministerios` | `{ "nome": "..." }` | **201** + `Location` + `MinisterioResponse` | 400 |
| `GET /api/v1/ministerios/{id}` | — | **200** | 404 |
| `PUT /api/v1/ministerios/{id}` | `{ "nome": "..." }` | **200** | 400, 404 |
| `PATCH /api/v1/ministerios/{id}/status` | `{ "status": "INATIVO" }` | **200** | 400, 404 |

- Ministério inativo **pode ser renomeado** (`PUT`) e reativado (`PATCH`): o 409 de escrita vale só nas rotas por ministério (decidido em 04/12/2026).
- **Não existe** `DELETE /ministerios/{id}`: ministério só é inativado, para preservar o histórico.
- **Não existe** `GET /ministerios` (listar todos) até o login, para um ministério não ver a lista dos outros.
- `MinisterioResponse`: `id`, `nome`, `status`, `criadoEm`.
- Até o login, qualquer um pode criar um ministério. Com o login, quem cria passa a ser `COORDENADOR` dele (registrado aqui para a spec de login).

## Evento de criação

Ao criar, publicar `MinisterioCriado(ministerioId)` via `ApplicationEventPublisher`, **dentro da transação**. Nesta etapa ninguém escuta; na etapa 4 o módulo `funcao` escuta com `@EventListener` (síncrono, mesma transação) para criar as funções padrão. Assim `ministerio` não depende de `funcao`.

## Integração com o tenant

Substituir a implementação permissiva do `MinisterioAcessoVerificador` (etapa 2):

| Situação na rota por ministério | Resposta |
|---|---|
| `X-Ministerio-Id` não existe | **404** `nao-encontrado`, "Ministério não encontrado." |
| Ministério `INATIVO` e método `GET`/`HEAD` | segue normalmente (histórico acessível) |
| Ministério `INATIVO` e método de escrita (`POST`, `PUT`, `PATCH`, `DELETE`) | **409** `conflito`, "Ministério inativo não aceita alterações." |

A consulta de existência e status é feita uma vez por requisição (consulta simples por id; cache fica para depois, se medir necessidade).

## Testes

Unitários: regras de `Ministerio` (criar, renomear com nome inválido, ativar/inativar idempotentes).

Integração:
1. Criar → 201 com `Location`; GET devolve o mesmo.
2. Dois ministérios com o mesmo nome → ambos criados.
3. Nome vazio ou > 120 → 400 com `errors.nome`.
4. GET/PUT/PATCH de id inexistente → 404.
5. Inativar e reativar.
6. Rota por ministério com ministério inexistente → 404.
7. Ministério inativo: GET em rota por ministério → 200; POST → 409 (usar a entidade de teste da etapa 2).
8. `DELETE /api/v1/ministerios/{id}` → 405.
9. Evento `MinisterioCriado` publicado uma vez por criação (`@RecordApplicationEvents`).

## Critérios de aceite

- [x] Todos os testes acima passam no CI.
- [x] O código antigo de `Ministerio` (unicidade de nome, delete) não volta.

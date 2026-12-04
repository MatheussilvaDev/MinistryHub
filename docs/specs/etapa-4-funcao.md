# Spec — Etapa 4: Função

> Status: **entregue** no [PR #6](https://github.com/matheussilvadev/ministryhub/pull/6), mergeado em 04/12/2026. Decisões: seções 6 e 7 do documento de decisões + grupos 2 e 3 (aprovados em 03/12/2026).
> Branch: `claude/project-thread-66a94s` · Depende da etapa 3.

## Objetivo

Cada ministério mantém sua própria lista de funções (vozes, instrumentos e outras), começando com um conjunto padrão.

## Modelo

`Funcao` — **por ministério** (`@TenantId`).

| Campo | Tipo | Regras |
|---|---|---|
| `id` | `Long` | identity |
| `ministerioId` | `Long` | `@TenantId`, `not null`, FK para `ministerio` `ON DELETE RESTRICT` |
| `nome` | `String` | obrigatório, `trim`, 2 a 60 caracteres |
| `tipo` | `TipoFuncao` (`VOZ`, `INSTRUMENTO`, `OUTRO`) | obrigatório, `STRING` |
| `ativa` | `boolean` | nasce `true` |
| auditoria | `Instant` | etapa 1 |

Migration `V3__funcao.sql`, com índice único **`(ministerio_id, lower(nome))`**.

Métodos de domínio: `Funcao.criar(nome, tipo)`, `alterar(nome, tipo)`, `ativar()`, `desativar()`.

## Regras

1. Nome obrigatório e **único por ministério**, comparando sem diferenciar maiúsculas e sem espaços nas pontas. Duplicado → **409** "Já existe uma função com este nome."
2. Função desativada continua nos vínculos existentes, mas **não pode ser atribuída a novos vínculos** (verificado na etapa 5).
3. **Função em uso não é excluída**, só desativada: `DELETE` de função vinculada a algum ministeriado → **409** "Função em uso. Desative-a em vez de excluir." A verificação é feita na hora (consulta `exists`), com a FK `ON DELETE RESTRICT` como rede de segurança. Não existe flag `can_delete` gravada.
   - Como `MinisteriadoFuncao` só chega na etapa 5, criar a porta `FuncaoUsoVerificador` com implementação temporária que retorna `false`; a etapa 5 substitui pela consulta real.
4. **Funções padrão** ao criar um ministério, na mesma transação, via listener do evento `MinisterioCriado` (etapa 3):

   | Nome | Tipo |
   |---|---|
   | Voz | `VOZ` |
   | Violão | `INSTRUMENTO` |
   | Teclado | `INSTRUMENTO` |
   | Baixo | `INSTRUMENTO` |
   | Bateria | `INSTRUMENTO` |
   | Guitarra | `INSTRUMENTO` |

   O listener precisa gravar com o tenant do **ministério recém-criado** (a rota de criação é global e o tenant atual é o sentinela). Fazer isso definindo o `TenantContext` explicitamente dentro do listener e restaurando depois, ou abrindo a sessão com `withOptions().tenantIdentifier(...)`. Cobrir com teste.

## Endpoints (por ministério, cabeçalho `X-Ministerio-Id`)

| Método e rota | Corpo | Sucesso | Erros |
|---|---|---|---|
| `GET /api/v1/funcoes?ativa=` | — | **200** lista ordenada por nome (sem paginação; listas pequenas) | 400 |
| `GET /api/v1/funcoes/{id}` | — | **200** | 404 |
| `POST /api/v1/funcoes` | `{ "nome", "tipo" }` | **201** + `Location` | 400, 409 |
| `PUT /api/v1/funcoes/{id}` | `{ "nome", "tipo" }` | **200** | 400, 404, 409 |
| `PATCH /api/v1/funcoes/{id}/status` | `{ "ativa": false }` | **200** | 400, 404 |
| `DELETE /api/v1/funcoes/{id}` | — | **204** | 404, 409 |

`FuncaoResponse`: `id`, `nome`, `tipo`, `ativa`.

## Testes

Unitários: regras de `Funcao` e do serviço (duplicidade, exclusão em uso com o verificador mockado).

Integração:
1. Criar ministério → as 6 funções padrão existem, com os tipos da tabela, só nesse ministério.
2. Criar função; nome duplicado com caixa e espaços diferentes (`" voz "`) → 409.
3. Mesmo nome em ministérios diferentes → permitido.
4. Desativar e reativar; filtro `?ativa=false`.
5. `DELETE` de função sem uso → 204; com uso (verificador retornando `true` via bean de teste) → 409.
6. **Isolamento**: B não lista, não lê (404), não altera (404), não desativa e não exclui função de A.
7. Ministério inativo: `POST /funcoes` → 409 (regra da etapa 3).

## Também nesta etapa

- Pendência da etapa 1: violação de chave estrangeira no banco (SQLSTATE `23503`) passa a virar **409** `conflito`, "O registro está vinculado a outros dados.", no `GlobalExceptionHandler`. É a rede de segurança do `DELETE` de função em uso. Coberto por um teste com a tabela só de teste `uso_funcao_teste`.

## Critérios de aceite

- [x] Testes acima passam no CI.
- [x] Teste de isolamento presente.
- [x] Remover do projeto a entidade de teste da etapa 2? **Não**: ela continua como teste do mecanismo; `Funcao` ganha o seu próprio.

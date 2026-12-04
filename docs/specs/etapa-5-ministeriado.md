# Spec — Etapa 5: Pessoa, Ministeriado e funções do ministeriado

> Status: **entregue** no [PR #7](https://github.com/matheussilvadev/ministryhub/pull/7), mergeado em 04/12/2026. Decisões: seções 6 e 7 do documento de decisões + grupo 3 (aprovado em 03/12/2026).
> Branch: `claude/project-thread-uiejuk` · Depende da etapa 4.

## Objetivo

Cadastrar os ministeriados de cada ministério com suas funções, indicando em cada função se a pessoa é `SERVO` ou está em `PREPARACAO`, reaproveitando a mesma `Pessoa` entre ministérios sem expor dados de um ministério para outro.

## Modelo

| Entidade | Escopo | Campos | Restrições |
|---|---|---|---|
| `Pessoa` | global | `id`, `nome` (2 a 120), `email` (obrigatório, normalizado) | `email` único |
| `Ministeriado` | por ministério (`@TenantId`) | `id`, `ministerioId`, `pessoa` (`@ManyToOne`), `status` (`ATIVO`/`INATIVO`), `dataEntrada` (`LocalDate`), `observacoes` (≤ 500) | único `(ministerio_id, pessoa_id)` |
| `MinisteriadoFuncao` | por ministério (`@TenantId`) | `id`, `ministerioId`, `ministeriado`, `funcao` (`@ManyToOne`), `tipoMinisteriado` (`SERVO`/`PREPARACAO`) | único `(ministeriado_id, funcao_id)` |

- `Ministeriado` tem `@OneToMany(mappedBy = "ministeriado", cascade = ALL, orphanRemoval = true)` para `MinisteriadoFuncao`. É **entidade própria**, não `@ManyToMany`, porque o `tipoMinisteriado` é por função.
- FKs em `ON DELETE RESTRICT`.
- Migrations: `V4__pessoa.sql`, `V5__ministeriado.sql` (inclui `ministeriado_funcao`). Índice em `ministeriado_funcao (funcao_id)` para a verificação de uso.
- Todas as tabelas com auditoria.

Métodos de domínio em `Ministeriado`: `criar(pessoa, dataEntrada, observacoes, funcoes)`, `alterarDados(dataEntrada, observacoes)`, `substituirFuncoes(...)`, `ativar()`, `inativar()`. Invariante: **pelo menos uma função**.

## Regras

### Decididas

1. Nome, e-mail e pelo menos uma função são obrigatórios.
2. Ministeriado inativo não aparece para ser escalado, mas continua no histórico.
3. Ministeriado vinculado a alguma escala não pode ser excluído (409). A verificação é feita na hora pela porta `VinculoEscalaVerificador`, que **por enquanto tem implementação que retorna `false`**. A listagem e o detalhe devolvem o campo calculado `podeExcluir`.
4. Só o coordenador do ministério cria, edita e inativa (aplicado quando houver login; nada a fazer nesta etapa).

### Confirmadas no grupo 3 (antes Propostas)

5. **E-mail normalizado** (`strip` + minúsculas, `Locale.ROOT`) antes de validar, salvar e buscar.
6. **Reaproveitamento por e-mail** (é assim que se sabe se a pessoa já existe: pelo e-mail normalizado, que é único): no cadastro, se já existir `Pessoa` com o e-mail, o ministeriado é ligado a ela; senão, uma nova `Pessoa` é criada.
7. Pessoa que **já é ministeriado do mesmo ministério** → **409** "Esta pessoa já é ministeriado deste ministério."
8. Ao reaproveitar uma pessoa, **a resposta não revela os outros ministérios dela** (nenhum DTO lista vínculos da pessoa).
9. A função vinculada tem que **ser do mesmo ministério e estar ativa**; senão **409** (função de outro ministério é tratada como inexistente: "Função {id} não encontrada.").
10. Substituir `FuncaoUsoVerificador` (etapa 4) pela consulta real em `ministeriado_funcao`.

### Detalhadas no grupo 3

11. **Pessoa já existe com outro nome**: mantém o nome salvo, ignora o enviado; a resposta mostra o nome salvo.
12. **Edição de nome e e-mail da `Pessoa`** pelo `PUT /ministeriados/{id}`:
    - permitida só se a pessoa estiver em **um único ministério**; se estiver em mais de um e o nome ou o e-mail mudar → **409** "Os dados pessoais desta pessoa são compartilhados com outro ministério e não podem ser alterados aqui.";
    - trocar para um e-mail que já pertence a outra `Pessoa` → **409**;
    - depois do login, só a própria pessoa edita (fica para a spec de login).
13. **Exclusão**: excluir o ministeriado remove as funções dele; a `Pessoa` **só é apagada se não sobrar nenhum vínculo** (outro ministeriado ou, no futuro, usuário). Isso altera a regra 11 original ("excluir o ministeriado não exclui a pessoa") por minimização de dados (LGPD).
14. **`PUT` substitui a lista inteira de funções** (mínimo uma). Um vínculo com função desativada que **já existia e continua na lista** é mantido; incluir agora uma função desativada → 409.
15. **Reativação** permitida (`INATIVO` → `ATIVO`); as funções são mantidas enquanto inativo.
16. **Defaults e limites**: `dataEntrada` opcional (hoje, no fuso `America/Sao_Paulo`, se ausente); `observacoes` ≤ 500; paginação padrão 20, máximo 100, ordenação por nome.
17. **Busca por nome** sem diferenciar maiúsculas e acentos (`unaccent(lower(nome)) like unaccent(lower(:nome))`, criada na etapa 1).

## Endpoints (por ministério, cabeçalho `X-Ministerio-Id`)

| Método e rota | Sucesso | Erros |
|---|---|---|
| `GET /api/v1/ministeriados?funcaoId=&status=&tipo=&nome=&page=&size=` | **200** página | 400 |
| `GET /api/v1/ministeriados/{id}` | **200** | 404 |
| `POST /api/v1/ministeriados` | **201** + `Location` | 400, 409 |
| `PUT /api/v1/ministeriados/{id}` | **200** | 400, 404, 409 |
| `PATCH /api/v1/ministeriados/{id}/status` | **200** | 400, 404 |
| `DELETE /api/v1/ministeriados/{id}` | **204** | 404, 409 |

Filtros da listagem: `funcaoId` (tem a função), `tipo` (`SERVO`/`PREPARACAO`, em alguma função; combinado com `funcaoId`, naquela função), `status`, `nome`. Todos opcionais e combináveis. Implementar com JPA Criteria/Specification ou consulta JPQL explícita; evitar N+1 (fetch das funções numa segunda consulta pelos ids da página).

### Corpo de `POST` e `PUT`

```json
{
  "nome": "Maria Silva",
  "email": "maria.silva@gmail.com",
  "dataEntrada": "2026-03-01",
  "observacoes": "Disponível só aos domingos",
  "funcoes": [
    { "funcaoId": 1, "tipoMinisteriado": "SERVO" },
    { "funcaoId": 4, "tipoMinisteriado": "PREPARACAO" }
  ]
}
```

`funcoes` sem `funcaoId` repetido (400 se repetir).

### `MinisteriadoResponse`

```json
{
  "id": 10,
  "pessoaId": 7,
  "nome": "Maria Silva",
  "email": "maria.silva@gmail.com",
  "status": "ATIVO",
  "dataEntrada": "2026-03-01",
  "observacoes": "Disponível só aos domingos",
  "funcoes": [
    { "funcaoId": 1, "nome": "Voz", "tipo": "VOZ", "funcaoAtiva": true, "tipoMinisteriado": "SERVO" }
  ],
  "podeExcluir": true
}
```

Página: `PaginaResponse<T>` próprio (`conteudo`, `pagina`, `tamanho`, `totalElementos`, `totalPaginas`), para não expor a serialização de `Page` do Spring.

## Testes

Unitários: invariantes de `Ministeriado` (mínimo de uma função, sem função repetida), normalização de e-mail, serviço com mocks para as regras 6, 7, 9, 11 a 14.

Integração (Testcontainers), no mínimo:
1. Cadastro com pessoa nova → cria `Pessoa` e `Ministeriado`.
2. **Reaproveitamento**: o mesmo e-mail (com caixa e espaços diferentes) em outro ministério → mesma `Pessoa`; a resposta não menciona o primeiro ministério.
3. **Duplicado** no mesmo ministério → 409.
4. Função **de outro ministério** → recusada; função **desativada** → 409.
5. Sem funções → 400.
6. Edição de nome de pessoa compartilhada → 409; de pessoa exclusiva → 200.
7. Exclusão: pessoa sem outro vínculo é apagada; com outro vínculo, permanece.
8. Exclusão com `VinculoEscalaVerificador` retornando `true` (bean de teste) → 409; `podeExcluir=false` na listagem.
9. `DELETE /funcoes/{id}` de função usada por um ministeriado → 409 (agora com a consulta real).
10. Filtros da listagem, inclusive `nome=joao` encontrando "João".
11. **Isolamento**: B não lista, não lê, não altera, não inativa e não exclui ministeriado de A; B não consegue vincular função de A.
12. Corrida de cadastro com o mesmo e-mail novo em dois ministérios → uma `Pessoa` só (a segunda transação recupera a pessoa após a violação de unicidade, ou responde 409 e o cliente repete; documentar a escolha no PR).

## Decisões tomadas na execução

- **Corrida de cadastro (caso 12)**: a segunda transação **recupera a pessoa**, sem 409. A pessoa é gravada com `insert ... on conflict (email) do nothing` (SQL nativo em `PessoaRepository`, tabela global): o PostgreSQL faz a segunda transação esperar a primeira e não inserir de novo; a busca seguinte encontra a pessoa. Tudo na mesma transação do cadastro, então uma falha depois (função desativada, por exemplo) desfaz a pessoa nova também.
- **Contagem de vínculos entre ministérios** (regras 12 e 13): `PessoaRepository.contarMinisteriados`, SQL nativo que devolve só um número (ver ADR 0002).
- **`PUT` sem `dataEntrada`** mantém a data atual (o padrão "hoje" vale só no cadastro). Sem `observacoes`, apaga.
- **Função repetida** na lista dá 400 com o erro em `errors.funcoesSemRepeticao`.
- **Mensagens 409**: "Este e-mail já pertence a outra pessoa." (regra 12), "A função {nome} está desativada e não pode ser atribuída." (regra 14), "Ministeriado vinculado a uma escala não pode ser excluído. Inative-o." (regra 3).
- **FKs compostas** em `ministeriado_funcao` (`(ministeriado_id, ministerio_id)` e `(funcao_id, ministerio_id)`): o banco também recusa vínculo entre ministérios. Para isso a `V5` acrescenta `unique (id, ministerio_id)` em `funcao`.
- `VinculoEscalaVerificador` recebe vários ids de uma vez (`comEscala(ids)`), para a listagem fazer uma consulta só quando a etapa 7 implementar a porta.
- `FuncaoUsoVerificadorTemporario` saiu; a porta é implementada por `FuncaoUsoVerificadorPorMinisteriado`.

## Critérios de aceite

- [x] Itens confirmados antes do início da etapa (ou ajustados aqui).
- [x] Testes acima passam no CI.
- [x] Nenhum DTO expõe entidades nem a lista de ministérios de uma pessoa.

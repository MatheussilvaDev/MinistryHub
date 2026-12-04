# ADR 0002 — Multi-tenancy por coluna `ministerio_id`, fechado por padrão

- **Status:** aceito
- **Data:** 04/12/2026; completado nas etapas 4 a 7 e revisado na etapa 8
- **Etapa:** 2 (multi-tenancy)

## Contexto

O MinistryHub atende vários ministérios na mesma instalação, e cada ministério só pode ver e alterar os próprios dados (funções, ministeriados, repertório, escalas). O primeiro usuário é um ministério só, mas a ideia é receber outros sem nova instalação.

O risco principal não é de desempenho: é um ministério ver dados de outro porque alguma consulta esqueceu o `where ministerio_id = ?`. O isolamento precisa ser automático, e o erro, se acontecer, precisa resultar em "nenhum dado" e não em "todos os dados".

Ainda não há login (fica para depois do MVP 1), então o ministério da requisição vem do cabeçalho `X-Ministerio-Id`.

## Decisão

**Banco único, schema compartilhado, coluna `ministerio_id`** (`bigint not null`) em toda tabela por ministério, filtrada pelo Hibernate:

1. O tenant é o ministério; o identificador é o `id` (`Long`) de `Ministerio`.
2. Cada entidade por ministério tem `@TenantId Long ministerioId`. O Hibernate acrescenta `ministerio_id = ?` a toda consulta dessa entidade (inclusive busca por id) e preenche a coluna ao inserir. O valor nunca vem do corpo da requisição.
3. O `TenantFilter` lê `X-Ministerio-Id` nas rotas por ministério (tudo sob `/api/v1` menos uma lista explícita de `RotasGlobais`), valida e guarda no `TenantContext` (`ThreadLocal`), limpando no fim da requisição. Cabeçalho ausente ou inválido → 400.
4. O `MinisterioTenantResolver` (`CurrentTenantIdentifierResolver<Long>`) entrega ao Hibernate o ministério do contexto. **Sem ministério no contexto, devolve o sentinela `-1`**, que não casa com nenhuma linha.
5. O modo "root" do Hibernate (`isRoot`), que deixaria uma sessão enxergar todos os tenants, **não é usado**.
6. A existência e o status do ministério são conferidos por uma porta, `MinisterioAcessoVerificador`, que fica em `shared` e é implementada pelo módulo `ministerio` (`MinisterioAcessoVerificadorPorStatus`, etapa 3): ministério inexistente → 404; inativo → leitura segue, escrita 409. É uma consulta por id (só o status) por requisição. Assim `shared` não depende de nenhuma feature.

## Alternativas consideradas

- **Banco por ministério**: isolamento mais forte, mas cada ministério novo exige criar banco, rodar migrations e gerenciar conexões separadas. Para dezenas de ministérios pequenos, o custo de operação não compensa.
- **Schema por ministério**: meio-termo, mas as migrations do Flyway precisam rodar em cada schema e o pool de conexões precisa trocar de schema por requisição. Também não compensa no tamanho atual.
- **Coluna com filtro manual** (`findByMinisterioId...` em cada repositório): simples de entender, mas depende de cada consulta lembrar do filtro. Um esquecimento vaza dados.
- **Sem tenant, usar o modo root** em rotas globais e jobs: prático, mas transforma o esquecimento em vazamento. Preferimos o sentinela: o código que precisar cruzar ministérios faz isso de forma explícita e restrita (hoje são duas consultas, listadas nas consequências, e cada uma devolve só um número ou um sim ou não).

## Consequências

- O filtro é automático: um repositório Spring Data comum já respeita o ministério, sem métodos especiais.
- Errar a rota (tratar uma rota por ministério como global, ou consultar uma entidade por ministério fora de uma requisição) resulta em lista vazia ou 404, nunca em dados de outro ministério.
- Toda entidade por ministério precisa do `@TenantId` e de um teste de isolamento. Na etapa 2 o teste usa uma entidade só de teste (`NotaTeste`); a partir da etapa 4, cada entidade real ganha o seu.
- Consultas nativas (SQL puro) **não** passam pelo filtro do Hibernate e precisam filtrar `ministerio_id` à mão. Evitar; quando usar, cobrir com teste de isolamento.
- **Gravar no tenant de outro ministério dentro da mesma transação** (etapa 4): a sessão do Hibernate fixa o tenant ao ser aberta, e trocar o `TenantContext` depois não muda nada. Quando uma rota global precisa gravar dados por ministério (as funções padrão criadas junto com o ministério), o código abre uma sessão filha com `session.sessionWithOptions().connection().tenantIdentifier(id).openSession()`: mesma conexão e mesma transação, tenant explícito, sem modo root. O código fica em `shared.tenant.GravacaoNoMinisterio`, extraído do `FuncoesPadraoListener` na etapa 6, quando apareceu o segundo caso (os momentos litúrgicos padrão).
- **Entidade global referenciada por entidade por ministério** (etapa 5): `Pessoa` é global e `Ministeriado` é o vínculo dela com cada ministério. Duas regras precisam saber se a pessoa está em outros ministérios (editar nome e e-mail só se estiver em um; apagar a pessoa quando não sobrar vínculo). Uma consulta JPA em `Ministeriado` contaria só o ministério atual, então `PessoaRepository.contarMinisteriados` é SQL nativo, de propósito: devolve só um número, nunca quais ministérios. Junto com o conflito de horário da escala (etapa 7), é a lista das consultas que atravessam ministérios.
- **FK composta como segunda barreira** (etapa 5): `ministeriado_funcao` aponta para `(id, ministerio_id)` de `ministeriado` e de `funcao`. Um vínculo entre registros de ministérios diferentes é recusado pelo banco, mesmo que a aplicação erre.
- **Conflito de horário entre ministérios** (etapa 7): `ConflitoHorarioEntreMinisteriosConsulta` é SQL nativo com `JdbcClient` e devolve só quais das pessoas perguntadas estão numa escala sobreposta de **outro** ministério (sim ou não por pessoa), nunca qual escala ou ministério. Com `contarMinisteriados`, completa a lista das consultas que atravessam ministérios (ver ADR 0010).
- **Tabela de ligação de `@ManyToMany`** (etapas 6 e 7): `musica_momento` e `escala_integrante_funcao` não têm `ministerio_id`, porque o Hibernate grava só as duas chaves. O isolamento fica com a aplicação, que só vincula momentos e funções buscados no ministério da requisição, e com os testes de isolamento (ver ADRs 0009 e 0010). Vínculo com dado próprio vira entidade com `@TenantId` e FKs compostas.
- `ThreadLocal` não atravessa threads: código assíncrono (`@Async`, filas) precisa repassar o ministério explicitamente. Hoje não há código assíncrono.
- Com o login, o ministério passa a vir do token (JWT); só o `TenantFilter` muda.
- Uma requisição CORS de preflight (`OPTIONS`) não leva o cabeçalho. Quando o frontend Angular (etapa 9) chegar, a configuração de CORS precisa responder o preflight antes do filtro ou o filtro precisa ignorá-lo.

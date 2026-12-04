# ADR 0003 — `Pessoa` global e `Ministeriado` como vínculo com o ministério

- **Status:** aceito
- **Data:** 03/12/2026 (decisão); registrado em 04/12/2026, na etapa 8
- **Etapa:** 5 (ministeriado)

## Contexto

Uma mesma pessoa pode servir em mais de um ministério: canta no Maranathá e toca no grupo de jovens, por exemplo. Cada ministério precisa dos próprios dados dela (situação, data de entrada, funções, observações), mas nome e e-mail são da pessoa, não do ministério.

Ao mesmo tempo, o isolamento entre ministérios (ADR 0002) proíbe que um ministério descubra em quais outros a pessoa está. E a LGPD pede guardar o mínimo: sem telefone, e nada de dados soltos quando a pessoa não estiver em nenhum ministério.

Mais adiante, com o login, a pessoa vai ter **uma** conta e escolher o ministério depois de entrar. Isso só funciona se ela for uma entidade só.

## Decisão

1. **`Pessoa` é global** (sem `@TenantId`): `id`, `nome`, `email`. O e-mail é obrigatório, único e gravado normalizado (sem espaços nas pontas, minúsculas com `Locale.ROOT`). É ele que diz se a pessoa já existe.
2. **`Ministeriado` é o vínculo** da pessoa com um ministério, por ministério (`@TenantId`): status, data de entrada, observações e funções. Único por `(ministerio_id, pessoa_id)`.
3. No cadastro, se já existe uma `Pessoa` com o e-mail, o ministeriado é ligado a ela e **o nome salvo é mantido**; senão, uma nova é criada. Dois cadastros simultâneos do mesmo e-mail novo não geram 409: `PessoaRepository.inserirSeNaoExistir` usa `insert ... on conflict (email) do nothing` e depois lê a pessoa gravada por qualquer uma das transações.
4. **Nome e e-mail só são editados se a pessoa estiver em um único ministério**; senão, 409. Trocar para o e-mail de outra pessoa também é 409. Com o login, só a própria pessoa vai editar os dados.
5. **Nenhuma resposta revela os outros ministérios** da pessoa. A única informação que atravessa ministérios é `PessoaRepository.contarMinisteriados`, SQL nativo que devolve só um número.
6. Excluir o ministeriado remove as funções e os tons dele; **a `Pessoa` só é apagada quando não sobra nenhum vínculo**.

## Alternativas consideradas

- **Ministeriado com nome e e-mail próprios**, repetidos em cada ministério: simples e sem dado global, mas a mesma pessoa teria cadastros divergentes, e o login (uma conta, vários ministérios) exigiria juntar os registros depois.
- **Pessoa por ministério** (com `@TenantId`) e uma tabela de "identidade" global só com o e-mail: isola mais, mas duplica nome e e-mail e não resolve nada que a regra 4 não resolva.
- **Atualizar o nome da pessoa no cadastro em outro ministério**: o último a cadastrar mudaria o nome que os outros ministérios veem, o que é uma forma de um ministério alterar dado de outro.
- **Telefone como identificador**: muda com frequência, é dado pessoal a mais e não serve para o login por e-mail planejado.

## Consequências

- `Pessoa` é a única entidade global referenciada por entidades por ministério, e por isso tem regras próprias no `CLAUDE.md` e no ADR 0002 (nenhuma consulta pode revelar em quais ministérios ela aparece).
- Quem cadastra um e-mail que já existe não descobre nada além do que já sabia: a resposta traz a pessoa com o nome salvo, sem dizer de onde ele veio.
- Um ministério não consegue corrigir sozinho o nome de uma pessoa que também está em outro. É o preço do isolamento; com o login, a própria pessoa resolve.
- `PessoaCadastroSimultaneoTest` cobre a corrida do item 3, e `MinisteriadoIsolamentoTest` cobre a mesma pessoa cadastrada em dois ministérios sem que um mexa no outro.

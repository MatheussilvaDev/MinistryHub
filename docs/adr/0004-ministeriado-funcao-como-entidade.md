# ADR 0004 — `MinisteriadoFuncao` como entidade própria, com o tipo por função

- **Status:** aceito
- **Data:** 03/12/2026 (decisão); registrado em 04/12/2026, na etapa 8
- **Etapa:** 5 (ministeriado)

## Contexto

O ministério quer saber quem já serve e quem ainda está em preparação. A primeira ideia era um campo `tipo` (`SERVO` ou `PREPARACAO`) no ministeriado. Mas a mesma pessoa pode ser servo na voz e estar aprendendo violão: o tipo é **da pessoa numa função**, não da pessoa.

A escala usa essa informação para avisar quando uma função ficou só com gente em preparação.

## Decisão

1. O vínculo entre ministeriado e função é a entidade **`MinisteriadoFuncao`** (tabela `ministeriado_funcao`), com `tipoMinisteriado` (`SERVO`/`PREPARACAO`), `@TenantId` e auditoria.
2. **`Ministeriado` é a raiz**: os vínculos mudam só pelos métodos dele (`substituirFuncoes`), com `@OneToMany(cascade = ALL, orphanRemoval = true)`. O construtor de `MinisteriadoFuncao` e o `alterarTipo` não são públicos.
3. O `PUT` substitui a lista inteira de funções (mínimo uma). Uma função que já estava no vínculo e foi desativada depois continua; uma função nova precisa estar ativa.
4. **FKs compostas** `(ministeriado_id, ministerio_id)` e `(funcao_id, ministerio_id)`: o banco recusa um vínculo entre registros de ministérios diferentes, mesmo que a aplicação erre (`MinisteriadoIsolamentoTest.bancoRecusaVinculoComFuncaoDeOutroMinisterio`).
5. Único por `(ministeriado_id, funcao_id)`; a API também recusa a mesma função repetida na lista (400).

## Alternativas consideradas

- **`tipo` no `Ministeriado`**: mais simples, mas não representa o caso real (servo numa função, aprendiz em outra).
- **`@ManyToMany` entre ministeriado e função** com o tipo numa coleção à parte: o JPA não guarda atributo na tabela de ligação de um `@ManyToMany`; seria preciso uma segunda estrutura para o tipo, sempre sincronizada com a primeira.
- **Duas listas de funções** (`funcoesServo` e `funcoesPreparacao`): evitaria a entidade, mas a mesma função poderia aparecer nas duas, e as consultas por função teriam de olhar duas tabelas.

## Consequências

- Os filtros da listagem (`funcaoId`, `tipo`) e o aviso "função só com `PREPARACAO`" da escala consultam uma tabela só.
- A diferença de critério fica registrada: vínculo **com dado próprio** vira entidade com `@TenantId` e FKs compostas (`MinisteriadoFuncao`, `TomVocalista`); vínculo **sem dado** fica `@ManyToMany` simples (`musica_momento`, `escala_integrante_funcao`), com o isolamento garantido pela aplicação (ADRs 0009 e 0010).
- A escala mostra o tipo **atual** do ministeriado em cada função do integrante; se ele perdeu a função depois de escalado, o tipo vem `null`.

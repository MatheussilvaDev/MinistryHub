# ADR 0009 — Repertório sem letras (só links) e tom por vocalista

- **Status:** aceito
- **Data:** 04/12/2026
- **Etapa:** 6 (repertório)

## Contexto

O repertório é a lista de músicas que o ministério canta. Na hora de montar a escala, o coordenador precisa saber em que momento da celebração cada música cabe, em que tom ela é tocada e onde estão a cifra e uma gravação de referência. Cada vocalista costuma cantar a mesma música num tom diferente, e a escala (etapa 7) usa esse tom quando não há outro informado.

Guardar a letra seria cômodo, mas letra e cifra são obras protegidas por direito autoral, e republicá-las num sistema com vários ministérios é redistribuição. Os sites de cifra e as plataformas de vídeo já têm o conteúdo, com licença.

## Decisão

1. **A letra não é guardada.** A música tem só título, artista, tom original, links de cifra e de referência, observações e os momentos litúrgicos. Os links precisam ser URLs absolutas `http` ou `https` (`Links.ehHttp`); outros esquemas, como `javascript:`, são recusados com 400.
2. **`Tom` é um value object** (`record`), com a nota de `A` a `G`, acidente opcional (`#` ou `b`) e `m` opcional para menor (`^[A-G](#|b)?m?$`). A entrada é normalizada (`" c#M "` vira `C#m`); enarmônicos não são convertidos. É gravado como texto por um `AttributeConverter` (`TomConverter`), aplicado com `@Convert` em cada campo, e o banco tem um `CHECK` com a mesma expressão.
3. **Tom por vocalista é entidade própria** (`TomVocalista`), um por par música e ministeriado, porque o vínculo tem um dado seu (o tom). Só ministeriado ativo com alguma função de voz pode ter tom. A `Musica` é a raiz: os tons mudam só por `definirTom` e `removerTom`, com `cascade = ALL, orphanRemoval = true`.
4. **Momentos da música são um `@ManyToMany` simples** (tabela `musica_momento`), porque o vínculo não tem dado próprio. É diferente de `MinisteriadoFuncao` (ADR 0004), que guarda o tipo do ministeriado na função.
5. **Momentos litúrgicos são tabela por ministério**, como as funções, com 13 padrões criados junto com o ministério pelo `MomentosPadraoListener`.
6. **Música repetida** (mesmo título e artista, sem diferenciar maiúsculas e acentos) é recusada pelo serviço, com um índice único como rede de segurança. Como `unaccent` não é `IMMUTABLE` e não pode entrar num índice, a migration cria `sem_acento(text)`, que chama `unaccent` com o dicionário fixo e se declara `IMMUTABLE`. O índice, a checagem do serviço e a busca usam a mesma função.

## Alternativas consideradas

- **Guardar a letra** (ou a cifra em texto): mais prático para projetar ou imprimir, mas é o risco de direito autoral que este ADR evita. Se um dia for necessário, o caminho é integrar com um serviço licenciado, não armazenar.
- **`Tom` como enum** com os 24 tons maiores e menores mais os enarmônicos: daria validação pelo tipo, mas 34 constantes como `C_SUSTENIDO_MENOR` deixam a API e o banco ilegíveis, e o texto `C#m` é o que os músicos escrevem.
- **`Tom` como `String` solta**: simples, mas a regra de formato ficaria espalhada entre DTO, serviço e entidade.
- **Tom do vocalista no ministeriado** (um tom só por pessoa): errado, porque o tom confortável depende da música.
- **`musica_momento` como entidade própria**, com `ministerio_id` e FKs compostas como em `ministeriado_funcao`: o banco garantiria que música e momento são do mesmo ministério. Custa uma entidade e um repositório a mais para uma tabela sem dado próprio. Ficamos com o `@ManyToMany`, como a spec pedia; a garantia fica na aplicação (abaixo).

## Consequências

- Nenhum DTO tem campo de letra; quem quiser a letra abre o link.
- `musica_momento` não tem `ministerio_id`: o Hibernate grava só as duas chaves (as colunas de auditoria têm `default now()`). Que música e momento sejam do mesmo ministério depende de o serviço só vincular momentos buscados pelo repositório, que já filtra pelo ministério da requisição; o `RepertorioIsolamentoTest` cobre a tentativa de usar um momento de outro ministério. `tom_vocalista`, que é entidade, tem `ministerio_id` e FKs compostas, e o banco recusa um tom com vocalista de outro ministério.
- Um momento ou um tom desativado depois do vínculo continua no vínculo; só vínculos novos exigem momento ativo (mesma regra das funções do ministeriado).
- Excluir um ministeriado remove os tons dele. Para isso o `ministeriado` publica `MinisteriadoSeraExcluido` antes de excluir, e o `repertorio` escuta, sem que `ministeriado` dependa de `repertorio`.
- A escala (etapa 7) escolhe o tom da música assim: o informado, senão o do vocalista, senão o original.

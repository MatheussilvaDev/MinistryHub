# ADR 0007 — Sem Lombok e sem MapStruct

- **Status:** aceito
- **Data:** 03/12/2026 (decisão); registrado em 04/12/2026, na etapa 8
- **Etapa:** 1 (base), vale para todas

## Contexto

O protótipo usava Lombok (`@Data`, `@Builder`) nas entidades e MapStruct para converter entidade em DTO. Os dois economizam digitação, mas geram código que não aparece no repositório: setters públicos em todas as entidades, `equals` e `hashCode` sobre campos que o Hibernate carrega sob demanda, mapeamentos decididos por convenção de nome.

O projeto é revisado linha a linha e serve de portfólio: quem lê precisa ver as regras no código, não inferir o que um processador de anotações produziu. E o Java 21 já resolve boa parte do que o Lombok resolvia.

## Decisão

1. **Sem Lombok.** Entidades têm construtor protegido para o JPA, uma fábrica ou construtor com as validações e **métodos de negócio** no lugar de setters (`inativar()`, `substituirFuncoes(...)`, `publicar(agora)`). Getters escritos à mão, só os necessários.
2. **Sem MapStruct.** Cada DTO de resposta tem um `static de(...)` que monta o record a partir da entidade; cada request tem, quando precisa, um `paraDados()` que entrega ao serviço um objeto de aplicação. Tudo explícito e procurável.
3. **DTOs são `record`s**, com Bean Validation nos componentes. Limpeza simples da entrada (tirar espaços das pontas, normalizar o tom) fica no construtor compacto, antes da validação.
4. Entidades não implementam `equals`/`hashCode` por campos; vale a identidade do objeto dentro da sessão.

## Alternativas consideradas

- **Lombok só com `@Getter`**: reduziria pouco código e manteria a dependência de um processador de anotações que mexe no compilador.
- **Records como entidades**: o JPA exige construtor sem argumentos e campos mutáveis; records não servem para entidade.
- **MapStruct com mapeamentos explícitos**: daria verificação em tempo de compilação, mas os mapeamentos aqui têm regra (ordenar funções por nome, esconder os outros ministérios da pessoa, converter datas para o fuso do ministério), que ficam mais claras em Java comum.

## Consequências

- Mais linhas, todas visíveis: getters e conversões aparecem na revisão e no `git blame`.
- Não há como alterar uma entidade sem passar por um método que conhece a regra; os testes de domínio exercitam esses métodos diretamente.
- Um campo novo exige mexer no `de(...)` do DTO à mão. Os testes de API pegam o esquecimento.

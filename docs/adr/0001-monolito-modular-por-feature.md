# ADR 0001 — Monólito modular organizado por feature

- **Status:** aceito
- **Data:** 03/12/2026; revisado em 04/12/2026 (etapa 8), para registrar as regras de dependência como ficaram no código
- **Etapa:** 1 (base do projeto)

## Contexto

O MinistryHub vai cuidar de ministérios, funções, ministeriados, repertório e escalas, e mais tarde vai se integrar ao MinistryAudio. É mantido por uma pessoa, roda num único banco PostgreSQL e também serve de portfólio, então a estrutura precisa ser fácil de ler e de evoluir.

O protótipo estava organizado por camada técnica (`controller`, `service`, `repository`, `dto`, `mapper`, `model`). Nesse formato, uma mudança em "ministeriado" espalha arquivos por seis pacotes, e nada impede um módulo de usar a classe interna de outro.

## Decisão

Uma única aplicação Spring Boot (um deploy, um banco), com o código **agrupado por feature de domínio**:

```
com.mathdev.ministryhub
├── shared          (api, domain, infra, tenant: o que todos os módulos usam)
├── ministerio      o ministério (tenant)
├── funcao          funções do ministério
├── ministeriado    pessoas e o vínculo delas com o ministério
├── repertorio      músicas, momentos litúrgicos e tons
└── escala          escalas, integrantes, músicas da escala e avisos
```

Dentro de cada feature, os mesmos subpacotes:

| Subpacote | Conteúdo |
|---|---|
| `api` | Controllers e DTOs (records) de entrada e saída |
| `application` | Serviços que orquestram os casos de uso e as transações |
| `domain` | Entidades, regras de negócio, eventos e exceções do domínio |
| `infra` | Repositórios Spring Data e integrações |

Regras de dependência (revisadas na etapa 8):

1. **As dependências seguem um sentido só**, na ordem em que os módulos foram construídos:

   ```
   escala → repertorio → ministeriado → funcao → ministerio → shared
   ```

   Um módulo pode usar as entidades e os repositórios dos módulos à sua direita. É o que o JPA pede: `MinisteriadoFuncao` referencia `Funcao`, `EscalaMusica` referencia `Musica`, e o serviço da escala busca ministeriados pelo repositório deles, filtrados pelo ministério da requisição.
2. **O caminho de volta é sempre uma porta ou um evento**, nunca um `import`:
   - **porta**: uma interface no módulo que precisa da resposta, implementada pelo módulo que a tem. Ex.: `funcao` pergunta se a função está em uso (`FuncaoUsoVerificador`) e `ministeriado` responde (ADR 0006); `shared` pergunta se o ministério existe e está ativo (`MinisterioAcessoVerificador`) e `ministerio` responde (ADR 0002);
   - **evento**: `MinisterioCriado` cria as funções e os momentos padrão, e `MinisteriadoSeraExcluido` remove os tons do vocalista, na mesma transação.
3. `shared` não depende de nenhuma feature.
4. Controllers nunca expõem entidades: a camada `api` converte para DTOs (`record`s).
5. Uma rota fica no módulo que tem os dados dela, mesmo que o caminho pertença a outro recurso: `GET /musicas/{id}/execucoes` sai das escalas, então o controller mora em `escala`.

## Alternativas consideradas

- **Pacotes por camada técnica** (o protótipo): simples no começo, mas esconde o domínio e acopla tudo com tudo.
- **Microsserviços desde o início**: deploy, observabilidade e consistência entre serviços custariam muito mais que o benefício para um time de uma pessoa. O MinistryAudio fica separado por outro motivo (processamento pesado em Python), não por estilo.
- **Spring Modulith** (ou ArchUnit) para verificar as fronteiras: pode entrar depois; por enquanto a convenção e a revisão de PR bastam.
- **Módulos totalmente isolados**, conversando só por serviços de aplicação e ids: evitaria o uso de entidades de outro módulo, mas obrigaria a trocar os relacionamentos JPA por ids soltos e a montar à mão o que hoje é um `join`. Para um monólito com um banco só, o sentido único de dependência dá a mesma proteção contra ciclos com muito menos código.

## Consequências

- Cada feature é lida e revisada num lugar só, e pode ser extraída para um serviço no futuro se precisar.
- As fronteiras entre módulos dependem de disciplina (e de revisão), não do compilador, até existir uma verificação automática. Hoje não há ciclo: nenhum módulo importa outro que esteja à sua esquerda na regra 1.
- Extrair um módulo para um serviço próprio exigiria trocar as referências JPA às entidades dele por ids; quanto mais à esquerda na cadeia, mais fácil (`escala` é o mais fácil; `ministerio` e `funcao`, dos quais quase todos dependem, os mais difíceis).
- Classes muito usadas por todos (erros, auditoria, configuração web) vivem em `shared` e precisam ficar pequenas para não virar um "utils" genérico.

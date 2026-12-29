# CLAUDE.md

Contexto e regras para quem desenvolve no MinistryHub (pessoas e agentes).

## O projeto

Sistema web para gestão de ministérios (de música, no primeiro uso): ministérios, funções, ministeriados, repertório e escalas. Multi-tenant: cada ministério enxerga só os próprios dados. Primeiro usuário real: Ministério de Música Maranathá. Também é portfólio Java, então clareza e testes importam tanto quanto funcionar.

Fonte da verdade:
- `docs/decisoes.md`: decisões de projeto.
- `docs/prd/`: PRD do MVP 1.
- `docs/specs/`: uma spec por etapa, com entregas e critérios de aceite.
- `docs/adr/`: decisões de arquitetura (contexto, decisão, alternativas, consequências), 0001 a 0011.
- `docs/publicacao.md`: como o sistema vai para o ar (Cloud Run, Neon, senha de entrada, backup).
- `docs/http/ministryhub.http`: o fluxo do README em requisições prontas (IntelliJ e VS Code).

## Stack

Java 21, Spring Boot 4.1 (Spring Framework 7, Hibernate 7), Maven Wrapper, PostgreSQL 17, Flyway, springdoc-openapi, JUnit 5, AssertJ, Mockito, Testcontainers, Docker Compose, GitHub Actions.

## Estrutura de pacotes

```
com.mathdev.ministryhub
├── MinistryhubApplication
├── shared
│   ├── api       ProblemType, GlobalExceptionHandler, ApiPaths, PaginaResponse
│   ├── domain    EntidadeAuditavel, RecursoNaoEncontradoException, RegraNegocioException
│   ├── infra     WebConfig (prefixo /api/v1), RelogioConfig (Clock), OpenApiConfig (Swagger)
│   └── tenant    TenantFilter, TenantContext, MinisterioTenantResolver, RotasGlobais, GravacaoNoMinisterio
└── <feature>     ministerio, funcao, ministeriado, repertorio, escala
    ├── api          controllers e DTOs
    ├── application  serviços (casos de uso, transações)
    ├── domain       entidades, regras, eventos
    └── infra        repositórios e integrações
```

Detalhes em `docs/adr/0001-monolito-modular-por-feature.md`.

## Convenções de nome

- Domínio em português sem acento (`Ministeriado`, `Funcao`, `criadoEm`); termos técnicos em inglês (`Controller`, `Service`, `Repository`, `Request`, `Response`).
- DTOs: `<Acao><Entidade>Request` e `<Entidade>Response`, por exemplo `CriarFuncaoRequest`, `FuncaoResponse`.
- Tabelas e colunas em `snake_case`, no singular (`ministeriado_funcao`, `criado_em`).
- Migrations: `V<n>__<descricao_snake_case>.sql` em `src/main/resources/db/migration`.

## Regras

- **Sem Lombok e sem MapStruct.** Entidades com construtores e métodos de negócio; mapeamento escrito à mão.
- **DTOs são `record`s.** Controllers nunca recebem nem devolvem entidades.
- Rotas com prefixo `/api/v1`, aplicado automaticamente a todo `@RestController` da aplicação: o controller declara só `@RequestMapping("/funcoes")`.
- Erros sempre em `ProblemDetail` com `type` `urn:ministryhub:problem:<tipo>` (ver `ProblemType`). Serviços lançam `RecursoNaoEncontradoException` (404) ou `RegraNegocioException` (409), com mensagem em português; nunca montam respostas HTTP. Violação de unicidade (23505) ou de chave estrangeira (23503) no banco também vira 409, como rede de segurança: a regra é o serviço conferir antes.
- Enums gravados como `STRING` (`@Enumerated(EnumType.STRING)`).
- Ids `Long`, `bigint generated always as identity`. Toda tabela tem `criado_em` e `atualizado_em` (`timestamptz not null`); entidades estendem `EntidadeAuditavel`.
- **Migrations são imutáveis**: uma migration que já foi para a `main` nunca é editada; corrige-se com uma nova. O Hibernate roda com `ddl-auto=validate`.
- Regras de negócio nas entidades e nos serviços, não nos controllers.
- **Toda entidade por ministério usa `@TenantId` e ganha um teste de isolamento** (o ministério B não lê nem altera dados do A). O campo é `@TenantId Long ministerioId` (coluna `ministerio_id bigint not null`), sem setter; o Hibernate filtra as consultas e preenche ao inserir. `ministerioId` nunca aparece em DTO de entrada. Detalhes em `docs/adr/0002-multi-tenancy-coluna-ministerio-id.md`.
- Dados padrão de um ministério novo (funções, temas) são criados por um ouvinte de `MinisterioCriado`, na mesma transação, gravando com `GravacaoNoMinisterio` (a sessão da rota global tem o tenant sentinela).
- Busca e unicidade sem acentos: `sem_acento(lower(...))`, função criada na `V6` que, ao contrário do `unaccent`, é `IMMUTABLE` e pode entrar em índice. A busca de ministeriados (etapa 5) usa `unaccent` direto, com o mesmo resultado.
- Entidade global que outras por ministério referenciam (hoje só `Pessoa`) não tem `@TenantId` e não pode revelar em quais ministérios aparece. As únicas consultas que atravessam ministérios de propósito são `PessoaRepository.contarMinisteriados` (SQL nativo, devolve só um número) e `ConflitoHorarioEntreMinisteriosConsulta` (SQL nativo, devolve só quais das pessoas perguntadas estão ocupadas em outro ministério); outra precisa de motivo registrado no ADR 0002.
- Regras que dependem de "agora" recebem o instante como parâmetro (o serviço usa o `Clock` de `RelogioConfig`), nunca chamam `now()` dentro da entidade.
- **Rota nova é documentada na OpenAPI**: `@Tag` no controller, `@Operation(summary = ...)` em cada método (o `DocumentacaoDaApiTest` exige) e `@ApiResponse(responseCode = "201")` na criação. Campos de request ganham `@Schema` com descrição e exemplo. O cabeçalho `X-Ministerio-Id` e as respostas 400, 404 e 409 em `ProblemDetail` são acrescentados pelo `OpenApiConfig`; não repita nos controllers.
- Rotas por ministério exigem o cabeçalho `X-Ministerio-Id`; as globais ficam listadas em `shared.tenant.RotasGlobais`. Sem ministério no contexto, o Hibernate usa o sentinela `-1` e nada é encontrado (fechado por padrão). Nada de modo root, e evite SQL nativo em entidade por ministério (não passa pelo filtro).
- Nenhuma credencial fixa em arquivo versionado além dos defaults de desenvolvimento.

## Como rodar

```bash
cp .env.example .env                    # opcional; sem ele valem os defaults
docker compose up -d                    # só o PostgreSQL
./mvnw spring-boot:run                  # aplicação em http://localhost:8080
docker compose --profile app up --build # banco + aplicação em containers
```

- Health: `GET /actuator/health`
- Dados do protótipo para testar à mão: perfil `exemplo` (`./mvnw spring-boot:run -Dspring-boot.run.profiles=exemplo`), classe `exemplo.DadosDeExemplo`. Carrega pelos serviços, uma vez só; mudou uma regra de cadastro, confira se a carga ainda passa (`DadosDeExemploTest`).
- Swagger UI: `/swagger-ui.html`

## Como testar

```bash
./mvnw verify    # precisa do Docker rodando (Testcontainers sobe um PostgreSQL 17)
```

- Testes de integração estendem `support.AbstractIntegrationTest` (contexto completo + PostgreSQL real, container compartilhado entre as classes, perfil `test`).
- Rota por ministério exige um ministério que exista: crie com `support.Ministerios.criar(mvc, nome)` e use o id devolvido (nunca um id fixo, o banco é compartilhado entre as classes). Tabelas por ministério têm chave estrangeira para `ministerio`. Todo ministério novo já nasce com as 6 funções padrão; para criar outra, use `support.Funcoes.criar(mvc, ministerio, nome, tipo)`. Ministeriados: `support.Ministeriados.criar(mvc, ministerio, nome, email, funcaoIds...)`, sempre com `Ministeriados.emailUnico(prefixo)`, porque a `Pessoa` é global e um e-mail repetido seria reaproveitado de outro teste. Todo ministério novo também nasce com os 8 temas padrão. Repertório: `support.Repertorio.criarMusica(...)`, `Repertorio.definirTom(...)` e `Repertorio.idPorNome(mvc, ministerio, "temas" ou "funcoes", nome)` para achar o id de um padrão ("Conversão", "Voz"). Escalas: `support.Escalas.criar(mvc, ministerio, titulo, dias)` (daqui a `dias` dias, 19h às 21h), `Escalas.adicionarIntegrante(...)` (devolve o id do integrante) e `Escalas.definirMusicas(...)`; datas sempre relativas a hoje (`Escalas.daquiA(dias, hora)`). Uma escala já realizada não muda pela API: para testar o passado, mova as datas com `update` no banco.
- Tabelas que só existem nos testes: migrations em `src/test/resources/db/migration-test` (versões a partir de `V900`).
- Testes da camada web podem usar `@WebMvcTest` com `MockMvcTester`. O `TenantFilter` entra no slice: declare `@MockitoBean MinisterioAcessoVerificador` e mande o `X-Ministerio-Id` (ou exclua o filtro, se o teste não for sobre ministério).
- Nomes de teste descrevem o comportamento em português: `regraDeNegocioDevolve409`.

## Fluxo de trabalho

- Uma etapa por vez (lista em `docs/decisoes.md`, seção 10), cada uma com a spec em `docs/specs/`.
- Cada etapa numa branch e num PR, com CI verde (`./mvnw verify` no GitHub Actions) e revisão do Matheus antes do merge.
- O núcleo Java é revisado linha a linha: prefira código explícito e pequeno a abstrações espertas, e explique no PR o que não for óbvio.
- Decisão de arquitetura nova → ADR em `docs/adr/`, com link na tabela de decisões do `README.md`.

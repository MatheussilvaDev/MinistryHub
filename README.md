# MinistryHub

[![CI](https://github.com/matheussilvadev/ministryhub/actions/workflows/ci.yml/badge.svg)](https://github.com/matheussilvadev/ministryhub/actions/workflows/ci.yml)
![Java 21](https://img.shields.io/badge/Java-21-blue)
![Spring Boot 4.1](https://img.shields.io/badge/Spring%20Boot-4.1-brightgreen)
![PostgreSQL 17](https://img.shields.io/badge/PostgreSQL-17-336791)

API para coordenadores de ministérios de música organizarem quem serve, em que função e o que se canta em cada celebração, no lugar de planilhas e grupos de WhatsApp. Atende vários ministérios na mesma instalação, cada um vendo só os próprios dados. O primeiro usuário real é o Ministério de Música Maranathá.

**Estado:** o backend do MVP 1 está completo (ministérios, funções, ministeriados, repertório e escalas). O próximo passo é o frontend Angular, num repositório separado. Login, convites por e-mail e confirmação pelo próprio escalado vêm depois do MVP 1.

> [!WARNING]
> A API ainda **não tem autenticação**: o login vem depois do MVP 1. Não a exponha na internet sem uma proteção na frente (na [publicação](docs/publicacao.md), uma senha de entrada no nginx).

## O que ela faz

- **Ministérios** isolados entre si: cada um nasce com 6 funções (Voz, Violão, Teclado, Baixo, Bateria, Guitarra) e 8 temas (Adoração, Cura e Libertação, Conversão, Marianas...).
- **Ministeriados** com uma ou mais funções, marcando em cada uma se a pessoa já serve (`SERVO`) ou está em `PREPARACAO`. A mesma pessoa pode estar em vários ministérios sem que um descubra o outro.
- **Repertório** com tom original, tom por vocalista, temas e links de cifra e referência. Sem letras, de propósito ([ADR 0009](docs/adr/0009-repertorio-sem-letras-e-tom-por-vocalista.md)).
- **Escalas** com integrantes, funções e músicas do dia, publicação, cancelamento, confirmação de presença e o histórico de cada música.
- **Avisos** na escala, que não bloqueiam: conflito de horário (inclusive com outro ministério, sem revelar qual), função só com gente em preparação, integrante que recusou e ministeriado inativo.

## Stack

Java 21 · Spring Boot 4.1 (Spring Framework 7, Hibernate 7) · Spring Web MVC · Spring Data JPA · Bean Validation · PostgreSQL 17 · Flyway · springdoc-openapi · JUnit 5 · AssertJ · Mockito · Testcontainers · Docker Compose · GitHub Actions.

Sem Lombok e sem MapStruct: entidades com métodos de negócio e mapeamento escrito à mão ([ADR 0007](docs/adr/0007-sem-lombok-e-sem-mapstruct.md)).

## Arquitetura

Monólito modular, com um pacote por feature e, dentro de cada um, `api` (controllers e DTOs), `application` (serviços e transações), `domain` (entidades e regras) e `infra` (repositórios). As dependências seguem um sentido só; quando um módulo precisa responder a outro que está antes dele, a conversa é por uma porta (interface) ou por um evento ([ADR 0001](docs/adr/0001-monolito-modular-por-feature.md)).

```mermaid
flowchart LR
    escala --> repertorio --> ministeriado --> funcao --> ministerio
    escala --> ministeriado
    escala --> funcao
    repertorio --> ministerio
    subgraph shared
        tenant["tenant: X-Ministerio-Id e filtro do Hibernate"]
        api["api: ProblemDetail e prefixo /api/v1"]
    end
    ministerio -.->|MinisterioCriado| funcao
    ministerio -.->|MinisterioCriado| repertorio
    ministeriado -.->|MinisteriadoSeraExcluido| repertorio
```

Setas cheias são dependências de código; as tracejadas, eventos publicados na mesma transação. Todos os módulos usam `shared`.

**Multi-tenancy:** banco único, coluna `ministerio_id` em toda tabela por ministério e `@TenantId` do Hibernate, que filtra toda consulta e preenche a coluna ao gravar. O ministério da requisição vem do cabeçalho `X-Ministerio-Id`; sem ele, o Hibernate recebe um id sentinela e nada é encontrado (fechado por padrão). As duas únicas consultas que atravessam ministérios são SQL nativo e devolvem só um número ou um sim ou não ([ADR 0002](docs/adr/0002-multi-tenancy-coluna-ministerio-id.md)).

### Modelo de dados

```mermaid
erDiagram
    MINISTERIO ||--o{ FUNCAO : tem
    MINISTERIO ||--o{ MINISTERIADO : tem
    MINISTERIO ||--o{ TEMA : tem
    MINISTERIO ||--o{ MUSICA : tem
    MINISTERIO ||--o{ ESCALA : tem
    PESSOA ||--o{ MINISTERIADO : "é, em cada ministério"
    MINISTERIADO ||--|{ MINISTERIADO_FUNCAO : "serve em"
    FUNCAO ||--o{ MINISTERIADO_FUNCAO : ""
    MUSICA }o--o{ TEMA : "musica_tema"
    MUSICA ||--o{ TOM_VOCALISTA : ""
    MINISTERIADO ||--o{ TOM_VOCALISTA : canta
    ESCALA ||--o{ ESCALA_INTEGRANTE : ""
    MINISTERIADO ||--o{ ESCALA_INTEGRANTE : "escalado como"
    ESCALA_INTEGRANTE }o--|{ FUNCAO : "escala_integrante_funcao"
    ESCALA ||--o{ ESCALA_MUSICA : ""
    MUSICA ||--o{ ESCALA_MUSICA : ""
    TEMA |o--o{ ESCALA_MUSICA : ""
    MINISTERIADO |o--o{ ESCALA_MUSICA : vocalista

    MINISTERIO {
        bigint id PK
        varchar nome
        varchar status "ATIVO, INATIVO"
    }
    PESSOA {
        bigint id PK
        varchar nome
        varchar email UK "global, normalizado"
    }
    MINISTERIADO {
        bigint id PK
        bigint ministerio_id FK
        bigint pessoa_id FK
        varchar status
        date data_entrada
    }
    MINISTERIADO_FUNCAO {
        bigint ministeriado_id FK
        bigint funcao_id FK
        varchar tipo_ministeriado "SERVO, PREPARACAO"
    }
    FUNCAO {
        bigint id PK
        bigint ministerio_id FK
        varchar nome
        varchar tipo "VOZ, INSTRUMENTO, OUTRO"
        boolean ativa
    }
    TEMA {
        bigint id PK
        bigint ministerio_id FK
        varchar nome
        integer ordem
    }
    MUSICA {
        bigint id PK
        bigint ministerio_id FK
        varchar titulo
        varchar artista
        varchar tom_original
        varchar link_cifra
        varchar link_referencia
    }
    TOM_VOCALISTA {
        bigint musica_id FK
        bigint ministeriado_id FK
        varchar tom
    }
    ESCALA {
        bigint id PK
        bigint ministerio_id FK
        varchar titulo
        timestamptz inicio
        timestamptz fim
        varchar status "RASCUNHO, PUBLICADA, CANCELADA"
    }
    ESCALA_INTEGRANTE {
        bigint escala_id FK
        bigint ministeriado_id FK
        varchar confirmacao "PENDENTE, CONFIRMADO, RECUSADO"
        varchar confirmacao_origem
    }
    ESCALA_MUSICA {
        bigint escala_id FK
        bigint musica_id FK
        integer ordem
        bigint tema_id FK
        varchar tom
        bigint vocalista_id FK
    }
```

Só `MINISTERIO` e `PESSOA` são globais; todas as outras tabelas têm `ministerio_id`. Toda tabela tem `criado_em` e `atualizado_em`, e o schema é das migrations do Flyway (`ddl-auto=validate`).

## Decisões principais

| ADR | Decisão |
|---|---|
| [0001](docs/adr/0001-monolito-modular-por-feature.md) | Monólito modular por feature, com dependências num sentido só e portas ou eventos no caminho de volta. |
| [0002](docs/adr/0002-multi-tenancy-coluna-ministerio-id.md) | Multi-tenancy por coluna `ministerio_id` com `@TenantId`, fechado por padrão, sem modo root. |
| [0003](docs/adr/0003-pessoa-global-e-ministeriado-como-vinculo.md) | `Pessoa` global, identificada pelo e-mail; `Ministeriado` é o vínculo dela com cada ministério. |
| [0004](docs/adr/0004-ministeriado-funcao-como-entidade.md) | `MinisteriadoFuncao` é entidade, porque o tipo (`SERVO`/`PREPARACAO`) é por função. |
| [0005](docs/adr/0005-funcoes-como-tabela.md) | Funções e temas (antes "momentos litúrgicos") são tabelas por ministério, não enums. |
| [0006](docs/adr/0006-exclusao-calculada-na-hora.md) | Se algo pode ser excluído é calculado na hora, com FK `RESTRICT` como rede de segurança. |
| [0007](docs/adr/0007-sem-lombok-e-sem-mapstruct.md) | Sem Lombok e sem MapStruct: o código que roda é o código que se lê. |
| [0008](docs/adr/0008-spring-boot-4-1.md) | Spring Boot 4.1, já que a linha 3.5 saiu do suporte open source. |
| [0009](docs/adr/0009-repertorio-sem-letras-e-tom-por-vocalista.md) | Repertório sem letras (só links) e tom por vocalista; `Tom` é um value object. |
| [0010](docs/adr/0010-escala-agregado-avisos-e-conflito-entre-ministerios.md) | Escala como agregado; avisos calculados; conflito entre ministérios sem expor o outro. |
| [0011](docs/adr/0011-hospedagem-cloud-run-e-neon.md) | Cloud Run e Neon, com o backend sem endereço público e uma senha de entrada até existir login. |

## Como rodar

Requisitos: **Java 21** e **Docker** (para o banco e para os testes). O Maven vem pelo wrapper (`./mvnw`).

```bash
cp .env.example .env      # opcional: sem ele valem os defaults de desenvolvimento
docker compose up -d      # sobe só o PostgreSQL 17
./mvnw spring-boot:run    # sobe a aplicação em http://localhost:8080 e aplica as migrations
```

Ou tudo em containers, sem Java na máquina:

```bash
docker compose --profile app up --build
```

- Swagger UI: http://localhost:8080/swagger-ui.html
- OpenAPI (JSON): http://localhost:8080/v3/api-docs
- Health check: http://localhost:8080/actuator/health

Para pôr o sistema na internet, veja [Publicação](docs/publicacao.md).

### Dados de exemplo

Para testar o app sem cadastrar tudo à mão, o perfil `exemplo` carrega os dados do protótipo visual: o ministério **Maranathá (exemplo)** com 10 ministeriados, 8 músicas (uma desativada), temas litúrgicos além dos padrão e 4 escalas a partir do próximo domingo (uma com 5 de 7 confirmados, uma recusa e o aviso de conflito com outro ministério).

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=exemplo
# ou, em containers:
SPRING_PROFILES_ACTIVE=exemplo docker compose --profile app up --build
```

O id do ministério aparece no log (`===== Dados de exemplo =====`): abra o app e informe esse código em "Abrir pelo código". A carga passa pelos serviços, com as mesmas regras da API, e só acontece uma vez; para recomeçar do zero, apague o banco com `docker compose down -v`. Fora do perfil `exemplo` nada é carregado.

### Testes

```bash
./mvnw verify
```

Os testes de integração sobem um PostgreSQL 17 real com Testcontainers, então o Docker precisa estar rodando. O CI roda o mesmo comando em todo PR.

## Usando a API

Todas as rotas ficam sob `/api/v1`. Fora de `/ministerios`, toda rota pertence a um ministério e exige o cabeçalho `X-Ministerio-Id`. Os ids abaixo são os de um banco novo; se o seu já tem dados, use os que as respostas devolverem. A data da escala precisa estar no futuro.

A mesma sequência está em [docs/http/ministryhub.http](docs/http/ministryhub.http), para rodar pelo IntelliJ ou pelo VS Code (extensão REST Client), e cada rota pode ser testada também pelo Swagger UI.

**1. Criar o ministério.** O id devolvido vai no cabeçalho das próximas chamadas.

```bash
curl -s -X POST http://localhost:8080/api/v1/ministerios \
  -H 'Content-Type: application/json' \
  -d '{"nome": "Ministério de Música Maranathá"}'
```

```json
{"id": 1, "nome": "Ministério de Música Maranathá", "status": "ATIVO", "criadoEm": "2026-12-04T16:46:49.154839Z"}
```

**2. Ver as funções padrão** (e os temas, em `/temas`).

```bash
curl -s http://localhost:8080/api/v1/funcoes -H 'X-Ministerio-Id: 1'
```

```json
[{"id": 4, "nome": "Baixo", "tipo": "INSTRUMENTO", "ativa": true}, ..., {"id": 1, "nome": "Voz", "tipo": "VOZ", "ativa": true}]
```

**3. Cadastrar um ministeriado**, servo na voz e em preparação no violão.

```bash
curl -s -X POST http://localhost:8080/api/v1/ministeriados \
  -H 'X-Ministerio-Id: 1' -H 'Content-Type: application/json' \
  -d '{"nome": "Ana Souza", "email": "ana.souza@example.com",
       "funcoes": [{"funcaoId": 1, "tipoMinisteriado": "SERVO"},
                   {"funcaoId": 2, "tipoMinisteriado": "PREPARACAO"}]}'
```

**4. Cadastrar uma música** no tema Conversão (tema 5) e o tom em que a Ana canta.

```bash
curl -s -X POST http://localhost:8080/api/v1/musicas \
  -H 'X-Ministerio-Id: 1' -H 'Content-Type: application/json' \
  -d '{"titulo": "Noite de Paz", "artista": "Franz Gruber", "tomOriginal": "G",
       "linkCifra": "https://www.cifraclub.com.br/", "temaIds": [5]}'

curl -s -X PUT http://localhost:8080/api/v1/musicas/1/tons/1 \
  -H 'X-Ministerio-Id: 1' -H 'Content-Type: application/json' \
  -d '{"tom": "A"}'
```

**5. Montar e publicar a escala**: criar, adicionar a Ana nas duas funções, definir as músicas e publicar.

```bash
curl -s -X POST http://localhost:8080/api/v1/escalas \
  -H 'X-Ministerio-Id: 1' -H 'Content-Type: application/json' \
  -d '{"titulo": "Missa de domingo 19h", "local": "Igreja Matriz",
       "inicio": "2027-03-07T19:00:00-03:00", "fim": "2027-03-07T21:00:00-03:00"}'

curl -s -X POST http://localhost:8080/api/v1/escalas/1/integrantes \
  -H 'X-Ministerio-Id: 1' -H 'Content-Type: application/json' \
  -d '{"ministeriadoId": 1, "funcaoIds": [1, 2]}'

curl -s -X PUT http://localhost:8080/api/v1/escalas/1/musicas \
  -H 'X-Ministerio-Id: 1' -H 'Content-Type: application/json' \
  -d '[{"musicaId": 1, "temaId": 5, "vocalistaId": 1}]'

curl -s -X POST http://localhost:8080/api/v1/escalas/1/publicar -H 'X-Ministerio-Id: 1'
```

A música entra no tom da Ana (`A`), não no original (`G`), e a escala avisa que o violão ficou só com quem está em preparação:

```json
{
  "id": 1, "titulo": "Missa de domingo 19h", "status": "PUBLICADA", "realizada": false,
  "integrantes": [{"id": 1, "ministeriadoId": 1, "nome": "Ana Souza", "confirmacao": "PENDENTE", ...}],
  "musicas": [{"ordem": 1, "titulo": "Noite de Paz", "tema": "Conversão", "tom": "A", "vocalista": "Ana Souza", ...}],
  "avisos": [{"tipo": "FUNCAO_SO_PREPARACAO", "mensagem": "A função Violão está só com ministeriados em preparação.", "funcaoId": 2, ...}]
}
```

**6. Registrar a confirmação** de presença (até existir login, quem registra é o coordenador).

```bash
curl -s -X PATCH http://localhost:8080/api/v1/escalas/1/integrantes/1/confirmacao \
  -H 'X-Ministerio-Id: 1' -H 'Content-Type: application/json' \
  -d '{"status": "CONFIRMADO"}'
```

### Erros

Todo erro sai em `application/problem+json` ([RFC 9457](https://www.rfc-editor.org/rfc/rfc9457)), com um `type` estável para o cliente tratar: `validacao` e `requisicao-invalida` (400), `nao-encontrado` (404), `conflito` (409) e `erro-interno` (500). Um segundo ministério não enxerga a escala do primeiro; para ele, ela simplesmente não existe:

```bash
curl -s -X POST http://localhost:8080/api/v1/ministerios \
  -H 'Content-Type: application/json' -d '{"nome": "Ministério Jovem"}'   # devolve o id 2

curl -s http://localhost:8080/api/v1/escalas/1 -H 'X-Ministerio-Id: 2'
```

```json
{"type": "urn:ministryhub:problem:nao-encontrado", "title": "Recurso não encontrado", "status": 404,
 "detail": "Escala não encontrada.", "instance": "/api/v1/escalas/1"}
```

## Testes

- **Unitários** das regras de domínio (`Escala`, `Ministeriado`, `Musica`, `Tom`, avisos da escala...), sem Spring.
- **Integração** com o contexto completo e PostgreSQL real (Testcontainers), um container compartilhado entre as classes.
- **Isolamento obrigatório**: toda entidade por ministério tem um teste em que o ministério B tenta listar, ler, alterar, excluir e vincular dados do A, e não consegue (`*IsolamentoTest`).
- Casos de corrida e de banco cobertos de propósito: cadastro simultâneo da mesma pessoa, FKs compostas recusando vínculo entre ministérios, consulta entre ministérios que não vaza nada.
- O documento OpenAPI também é testado (`DocumentacaoDaApiTest`): toda rota tem descrição e as rotas por ministério documentam o cabeçalho.

## Documentação

- [Decisões de projeto](docs/decisoes.md): escopo, modelo, regras de negócio e o que vem depois.
- [PRD do MVP 1](docs/prd/mvp1-ministryhub.md) e [specs por etapa](docs/specs/), com os critérios de aceite de cada uma.
- [ADRs](docs/adr/): as decisões de arquitetura, com contexto, alternativas e consequências.
- [CLAUDE.md](CLAUDE.md): convenções e regras do código, para quem desenvolve (pessoas e agentes).

## Próximos passos

1. Frontend Angular (repositório separado).
2. Login com Spring Security e JWT, papéis por ministério (`COORDENADOR`, `MINISTERIADO`) e o ministério vindo do token em vez do cabeçalho.
3. Convite do ministeriado por e-mail e confirmação de presença pelo próprio escalado.
4. MinistryAudio: separação de faixas, transposição e velocidade, ligado ao repertório.

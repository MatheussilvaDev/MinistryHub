# PRD — MinistryHub, MVP 1

> Status: **backend do MVP 1 completo** (etapas 1 a 8). Atualizado em 04/12/2026. Falta o frontend (etapa 9).
> Fonte das decisões: [`docs/decisoes.md`](../decisoes.md). Cada etapa de execução tem sua spec em `docs/specs/`.

## 1. Problema

Coordenadores de ministérios de música organizam integrantes, funções, escalas e repertório em planilhas e grupos de WhatsApp. Isso gera:

- escalas montadas sem saber quem está disponível ou apto para cada função;
- repertório espalhado (tom de cada vocalista, cifra, histórico) e difícil de reaproveitar;
- nenhuma visão de quem está em preparação e quem já serve.

O primeiro usuário real é o **Ministério de Música Maranathá**, mas o sistema atende vários ministérios (multi-tenant) desde o início.

O projeto também é **portfólio para vagas Java**: o código, os testes e as decisões (ADRs) precisam ser legíveis e justificáveis em entrevista.

## 2. Objetivos do MVP 1

1. Cadastrar ministérios e manter os dados de cada um isolados dos demais.
2. Cadastrar as funções de cada ministério (vozes, instrumentos, outras).
3. Cadastrar ministeriados com suas funções, marcando em cada função se a pessoa é `SERVO` ou está em `PREPARACAO`.
4. Manter o repertório do ministério: músicas, momentos litúrgicos, tom original e tom por vocalista, links de cifra e referência.
5. Montar escalas com o repertório do dia, avisar conflitos e lacunas, e registrar a confirmação de presença.
6. Ter uma interface web (Angular, repositório separado) para o coordenador usar o sistema.

**O MVP 1 não tem login** (decisão de 03/12/2026). Até lá, quem usa o sistema é o coordenador, identificando o ministério pelo cabeçalho `X-Ministerio-Id`, e é ele quem registra a confirmação de presença de cada escalado.

### Fora do MVP 1 (próximos passos, nesta ordem de prioridade)

- **Login e perfis** (`COORDENADOR`, `MINISTERIADO` por ministério): Spring Security com JWT próprio (access token de 15 min, refresh token em cookie httpOnly); o tenant passa a vir do token.
- **Convite do ministeriado** por e-mail com link para definir a senha (Mailpit local, serviço gratuito em produção).
- Confirmação de presença pelo próprio escalado (por link ou pelo app), usando a `confirmacaoOrigem` já prevista no modelo.
- Agenda com link `.ics`.
- MinistryAudio (MVP 2): separação de faixas, transposição, velocidade, ligado ao repertório.
- Upload aberto a todos, geração de 2ª e 3ª voz, app mobile (PWA primeiro).
- Escolha de hospedagem, antes do primeiro deploy.

## 3. Personas

| Persona | O que precisa no MVP 1 |
|---|---|
| **Coordenador** | Cadastrar ministeriados, funções e repertório; montar e publicar escalas; registrar quem confirmou. |
| **Ministeriado** | No MVP 1, recebe a escala pelo coordenador (fora do sistema). Acesso próprio vem com o login. |
| **Avaliador de portfólio** | Ler o código e entender as decisões rapidamente. |

## 4. Escopo por entrega

A execução é dividida em etapas, cada uma com uma branch, um PR e uma revisão do Matheus.

| Etapa | Entrega | Spec | Status |
|---|---|---|---|
| 1 | Base: estrutura, Docker, Flyway, erros, CI, `CLAUDE.md` | [etapa-1-base](../specs/etapa-1-base.md) | Entregue ([PR #3](https://github.com/matheussilvadev/ministryhub/pull/3)) |
| 2 | Multi-tenancy com teste de isolamento | [etapa-2-multi-tenancy](../specs/etapa-2-multi-tenancy.md) | Entregue ([PR #4](https://github.com/matheussilvadev/ministryhub/pull/4)) |
| 3 | `Ministerio` | [etapa-3-ministerio](../specs/etapa-3-ministerio.md) | Entregue ([PR #5](https://github.com/matheussilvadev/ministryhub/pull/5)) |
| 4 | `Funcao` | [etapa-4-funcao](../specs/etapa-4-funcao.md) | Entregue ([PR #6](https://github.com/matheussilvadev/ministryhub/pull/6)) |
| 5 | `Pessoa`, `Ministeriado`, `MinisteriadoFuncao` | [etapa-5-ministeriado](../specs/etapa-5-ministeriado.md) | Entregue ([PR #7](https://github.com/matheussilvadev/ministryhub/pull/7)) |
| 6 | Repertório | [etapa-6-repertorio](../specs/etapa-6-repertorio.md) | Entregue ([PR #8](https://github.com/matheussilvadev/ministryhub/pull/8)) |
| 7 | Escala e confirmação de presença | [etapa-7-escala](../specs/etapa-7-escala.md) | Entregue ([PR #9](https://github.com/matheussilvadev/ministryhub/pull/9)) |
| 8 | Documentação (README, ADRs, Swagger) | [etapa-8-documentacao](../specs/etapa-8-documentacao.md) | Em revisão |
| 9 | Frontend Angular (repositório separado) | [etapa-9-frontend](../specs/etapa-9-frontend.md) | Spec em revisão |

## 5. Requisitos não funcionais

- **Isolamento entre ministérios**: nenhum dado por ministério é lido, alterado ou vinculado por outro ministério. Coberto por testes de integração em toda etapa que cria entidade por ministério.
- **Fechado por padrão**: sem tenant identificado, consultas a entidades por ministério não devolvem nada.
- **Erros padronizados**: `ProblemDetail` (RFC 9457, sucessora da RFC 7807) com `type` no formato `urn:ministryhub:problem:<tipo>`.
- **Banco versionado**: Flyway; `ddl-auto` em `validate`.
- **Testes**: unitários das regras de negócio e integração com Testcontainers (PostgreSQL real). O CI roda `mvn verify` em todo PR.
- **LGPD**: guardar só os dados necessários (sem telefone); apagar a `Pessoa` quando ela não tiver mais nenhum vínculo.
- **Sem autenticação no MVP 1**: a API não deve ficar exposta na internet sem proteção na frente (ex.: autenticação básica no proxy) até o login existir.
- **Legibilidade**: sem Lombok e sem MapStruct; entidades com construtores e métodos de negócio; DTOs como records.

## 6. Stack

Backend: Java 21, Spring Boot 4.1 (Spring Framework 7, Hibernate 7), Maven, Spring Web MVC, Spring Data JPA, Bean Validation, PostgreSQL 17, Flyway, springdoc-openapi, JUnit 5, AssertJ, Mockito, Testcontainers, Docker Compose, GitHub Actions. Frontend: Angular (repositório separado).

## 7. Métricas de sucesso

- O Ministério Maranathá cadastra todos os seus ministeriados, funções e repertório no sistema.
- Escalas do Maranathá montadas no sistema em vez de planilha.
- `mvn verify` verde no CI em todos os PRs; teste de isolamento presente em toda entidade por ministério.

## 8. Questões em aberto

- Frontend: decisões aprovadas (grupo 5, mobile-first); implementação conforme a [spec da etapa 9](../specs/etapa-9-frontend.md).
- Hospedagem: decidir antes do primeiro deploy.
- Agenda: abordagem `.ics` confirmada, detalhes depois do MVP 1.

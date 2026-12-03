# PRD — MinistryHub, MVP 1

> Status: **rascunho vivo**. Atualizado em 03/12/2026 conforme as decisões fecham.
> Fonte das decisões: `docs/decisoes.md` (a publicar). Cada etapa de execução tem sua spec em `docs/specs/`.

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
4. Montar escalas com o repertório do dia e permitir que o escalado confirme presença. *(especificação a fazer)*
5. Manter o repertório do ministério. *(campos finais a definir)*
6. Login e perfis (`COORDENADOR`, `MINISTERIADO`) por ministério. *(especificação a fazer)*

### Fora do MVP 1

- MinistryAudio (separação de faixas, transposição): é o MVP 2, serviço separado.
- Agenda com link `.ics`, upload aberto a todos, geração de 2ª e 3ª voz, app mobile.

## 3. Personas

| Persona | O que precisa |
|---|---|
| **Coordenador** | Cadastrar e manter ministeriados e funções, montar escalas, ver quem confirmou. |
| **Ministeriado** | Ver as próprias escalas, confirmar presença, consultar o repertório. |
| **Avaliador de portfólio** | Ler o código e entender as decisões rapidamente. |

## 4. Escopo por entrega

A execução é dividida em etapas, cada uma com uma branch, um PR e uma revisão do Matheus.

| Etapa | Entrega | Spec | Status da spec |
|---|---|---|---|
| 1 | Base: estrutura, Docker, Flyway, erros, CI, `CLAUDE.md` | [etapa-1-base](../specs/etapa-1-base.md) | Pronta |
| 2 | Multi-tenancy com teste de isolamento | [etapa-2-multi-tenancy](../specs/etapa-2-multi-tenancy.md) | Pronta |
| 3 | `Ministerio` | [etapa-3-ministerio](../specs/etapa-3-ministerio.md) | Pronta |
| 4 | `Funcao` | [etapa-4-funcao](../specs/etapa-4-funcao.md) | Pronta (depende de 1 ponto do grupo 3) |
| 5 | `Pessoa`, `Ministeriado`, `MinisteriadoFuncao` | [etapa-5-ministeriado](../specs/etapa-5-ministeriado.md) | Aguarda confirmação do grupo 3 |
| 6 | Documentação (README, ADRs, Swagger) | [etapa-6-documentacao](../specs/etapa-6-documentacao.md) | Pronta |
| — | Login e perfis | a escrever | Pendente |
| — | Escala e confirmação de presença | a escrever | Pendente |
| — | Repertório | a escrever | Pendente |

## 5. Requisitos não funcionais

- **Isolamento entre ministérios**: nenhum dado por ministério é lido, alterado ou vinculado por outro ministério. Coberto por testes de integração em toda etapa que cria entidade por ministério.
- **Fechado por padrão**: sem tenant identificado, consultas a entidades por ministério não devolvem nada.
- **Erros padronizados**: `ProblemDetail` (RFC 9457, sucessora da RFC 7807) com `type` no formato `urn:ministryhub:problem:<tipo>`.
- **Banco versionado**: Flyway; `ddl-auto` em `validate`.
- **Testes**: unitários das regras de negócio e integração com Testcontainers (PostgreSQL real). O CI roda `mvn verify` em todo PR.
- **LGPD**: guardar só os dados necessários (sem telefone); apagar a `Pessoa` quando ela não tiver mais nenhum vínculo *(aguarda confirmação do grupo 3)*.
- **Legibilidade**: sem Lombok e sem MapStruct; entidades com construtores e métodos de negócio; DTOs como records.

## 6. Stack

Java 21, Spring Boot 4.1 (Spring Framework 7, Hibernate 7), Maven, Spring Web MVC, Spring Data JPA, Bean Validation, PostgreSQL 17, Flyway, springdoc-openapi, JUnit 5, AssertJ, Mockito, Testcontainers, Docker Compose, GitHub Actions.

## 7. Métricas de sucesso

- O Ministério Maranathá cadastra todos os seus ministeriados e funções no sistema.
- Escalas montadas no sistema em vez de planilha (após a etapa de Escala).
- `mvn verify` verde no CI em todos os PRs; teste de isolamento presente em toda entidade por ministério.

## 8. Questões em aberto

- Regras do grupo 3 (ver spec da etapa 5).
- Login: JWT ou sessão; fluxo de convite do ministeriado.
- Escala: modelo (evento, data, funções necessárias, escalados), conflitos de horário, aviso de função só com `PREPARACAO`.
- Repertório: campos finais (tom por vocalista, momento litúrgico, link de cifra, histórico).
- Agenda: confirmar abordagem `.ics`.

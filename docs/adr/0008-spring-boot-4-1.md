# ADR 0008 — Spring Boot 4.1 (Spring Framework 7, Hibernate 7)

- **Status:** aceito
- **Data:** 03/12/2026 (decisão); registrado em 04/12/2026, na etapa 8
- **Etapa:** 1 (base)

## Contexto

O protótipo estava no Spring Boot 3. Em dezembro de 2026, a linha 3.5 já tinha saído do suporte open source (30/06/2026), e a 4.x era a linha atual, com Spring Framework 7, Hibernate 7 e Jakarta EE 11. Como o projeto foi reescrito do zero (ADR 0001), não havia código para migrar, só a escolha de onde começar.

## Decisão

Usar **Spring Boot 4.1** (hoje 4.1.3) com Java 21, mantendo a versão estável mais recente da linha 4.1. Na prática, isso trouxe:

- **Starters modulares**: `spring-boot-starter-webmvc`, `spring-boot-starter-flyway` e os starters de teste por tecnologia (`spring-boot-starter-webmvc-test`, `spring-boot-starter-data-jpa-test`).
- **Hibernate 7**: `@TenantId` com `CurrentTenantIdentifierResolver<Long>` e `sessionWithOptions().connection().tenantIdentifier(...)` para gravar no ministério certo dentro da mesma transação (ADR 0002).
- **JSpecify** (`@Nullable`) para marcar o que pode ser nulo em DTOs e assinaturas.
- **`MockMvcTester`** (AssertJ) nos testes de API e **Testcontainers 2** (`org.testcontainers.postgresql.PostgreSQLContainer`) com `@ServiceConnection`.
- **springdoc-openapi 3**, a linha compatível com o Boot 4.

## Alternativas consideradas

- **Spring Boot 3.5**: mais exemplos e respostas prontas na internet, mas começar um projeto novo numa linha fora do suporte open source seria uma migração já contratada.
- **Spring Boot 4.0**: a 4.1 já estava estável, com as correções da primeira versão da linha.

## Consequências

- Algumas bibliotecas e exemplos ainda estão na API do Boot 3; ao copiar configuração, conferir os nomes de pacote e de starter (por exemplo, `org.springframework.boot.webmvc.test.autoconfigure`).
- O CI e o Dockerfile usam Java 21, a versão mínima que o projeto assume.
- Atualizações de patch da linha 4.1 entram sem ADR; mudar de linha (4.2, 5.0) pede revisão deste.

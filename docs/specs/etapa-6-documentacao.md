# Spec — Etapa 6: Documentação

> Status: **pronta para execução** (depois da etapa 5).
> Branch: `etapa-6/documentacao`.

## Objetivo

Deixar o repositório pronto para ser lido por quem avalia o portfólio em poucos minutos.

## Entregas

1. **README.md**
   - O que é o MinistryHub, para quem e o estado atual (MVP 1 em andamento).
   - Diagrama do modelo de dados (Mermaid `erDiagram`) e da estrutura de módulos.
   - Como rodar: requisitos, `.env`, `docker compose`, `./mvnw spring-boot:run`, `./mvnw verify`.
   - Exemplos de chamadas (`curl`) do fluxo: criar ministério → listar funções padrão → cadastrar ministeriado.
   - Decisões principais em uma linha cada, com link para os ADRs.
   - Badge do CI.
2. **ADRs** em `docs/adr/` (formato: contexto, decisão, alternativas, consequências). Conferir e completar:
   - 0001 Monólito modular por feature
   - 0002 Multi-tenancy por coluna `ministerio_id` (etapa 2)
   - 0003 `Pessoa` global e `Ministeriado` como vínculo
   - 0004 `MinisteriadoFuncao` como entidade própria (tipo por função)
   - 0005 Funções como tabela, não enum
   - 0006 Exclusão calculada na hora (sem `can_delete`)
   - 0007 Sem Lombok e sem MapStruct
   - 0008 Spring Boot 4.1
3. **OpenAPI**: descrições nos endpoints e schemas (`@Operation`, `@Schema`), o cabeçalho `X-Ministerio-Id` documentado como parâmetro global das rotas por ministério, exemplos de erro `ProblemDetail`.
4. **Coleção de requisições**: arquivo `.http` (IntelliJ/VS Code) em `docs/http/`.
5. `CLAUDE.md` revisado com o que mudou nas etapas.
6. `docs/decisoes.md` e este PRD atualizados.

## Critérios de aceite

- [ ] Alguém que nunca viu o projeto consegue rodar e testar seguindo só o README.
- [ ] Swagger UI mostra todos os endpoints com exemplos.
- [ ] Todos os ADRs listados existem.

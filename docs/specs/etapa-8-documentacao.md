# Spec — Etapa 8: Documentação

> Status: **em revisão** (fecha o backend do MVP 1).
> Branch: `claude/project-thread-8avepj`.

## Objetivo

Deixar o repositório pronto para ser lido por quem avalia o portfólio em poucos minutos.

## Entregas

1. **README.md**
   - O que é o MinistryHub, para quem e o estado atual (backend do MVP 1 completo).
   - Diagrama do modelo de dados (Mermaid `erDiagram`) e da estrutura de módulos.
   - Como rodar: requisitos, `.env`, `docker compose`, `./mvnw spring-boot:run`, `./mvnw verify`.
   - Exemplos de chamadas (`curl`) do fluxo: criar ministério → listar funções padrão → cadastrar ministeriado → cadastrar música → montar e publicar escala → registrar confirmação.
   - Aviso claro: até o login (pós-MVP 1), a API não tem autenticação e não deve ser exposta na internet sem proteção na frente.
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
   - 0009 Repertório sem letras (só links) e tom por vocalista
   - 0010 Escala: confirmação registrada pelo coordenador até o login; conflito entre ministérios sem expor o outro ministério
3. **OpenAPI**: descrições nos endpoints e schemas (`@Operation`, `@Schema`), o cabeçalho `X-Ministerio-Id` documentado como parâmetro global das rotas por ministério, exemplos de erro `ProblemDetail`.
4. **Coleção de requisições**: arquivo `.http` (IntelliJ/VS Code) em `docs/http/`.
5. `CLAUDE.md` revisado com o que mudou nas etapas.
6. `docs/decisoes.md` e este PRD atualizados.

## Critérios de aceite

- [ ] Alguém que nunca viu o projeto consegue rodar e testar seguindo só o README.
- [x] Swagger UI mostra todos os endpoints com exemplos (coberto por `DocumentacaoDaApiTest`).
- [x] Todos os ADRs listados existem.

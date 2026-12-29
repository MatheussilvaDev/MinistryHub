# MinistryHub — Decisões de projeto

Atualizado em 04/12/2026, na etapa 8 (o backend do MVP 1 está completo). Consolida as decisões sobre o MinistryHub e o MinistryAudio. As decisões de 03/12/2026 fecharam tudo o que estava como Proposto ou Pendente, em quatro grupos revisados pelo Matheus.

Legenda:
- **[Decidido]**: confirmado explicitamente.
- **[Adiado]**: fora do MVP 1, com a direção já combinada.
- **[Pendente]**: ainda precisa ser definido.

Detalhes de execução ficam no [PRD do MVP 1](prd/mvp1-ministryhub.md) e nas [specs por etapa](specs/); as decisões de arquitetura, com alternativas e consequências, nos [ADRs](adr/).

---

## 1. Contexto

- O MinistryHub é um sistema de gestão de ministérios (integrantes, funções, escalas e repertório). O primeiro usuário real é o Ministério de Música Maranathá.
- Atende **vários ministérios** (multi-tenant).
- Também é **portfólio para vagas Java**: código limpo, testes, ADRs e decisões explicadas.
- O **MinistryAudio** (separação de faixas, transposição, velocidade) é um serviço separado, integrado ao MinistryHub no futuro.

## 2. Escopo e MVPs [Decidido]

| MVP | Conteúdo |
|---|---|
| **MVP 1: MinistryHub** | Ministérios, funções, ministeriados, repertório, escalas com o repertório de cada escala, confirmação de presença registrada pelo coordenador, frontend Angular. **Sem login.** |
| **Depois do MVP 1** | Login e perfis, convite do ministeriado por e-mail, confirmação pelo próprio escalado, agenda (link `.ics`) |
| **MVP 2: MinistryAudio** | Upload, separação de faixas, player com transposição, velocidade e loop A-B, ligado ao repertório |
| **Depois** | Upload aberto para todos os ministeriados, geração de 2ª e 3ª voz, app mobile |

Decidido no MVP 1:
- Escala com o repertório do dia (o elo entre MinistryHub e MinistryAudio).
- Confirmação de presença **registrada pelo coordenador** (sem login); o modelo guarda a origem da confirmação para o link ou o login entrarem depois sem migração.
- Aviso de conflito de horário, inclusive entre ministérios (sem revelar o outro ministério).
- Aviso na escala quando uma função ficar só com ministeriados em `PREPARACAO`.
- Repertório com tom original, tom por vocalista, temas, link da cifra e de referência (sem guardar letras). O histórico de execuções sai das escalas.
- LGPD: guardar só os dados necessários (sem telefone); apagar a `Pessoa` quando não sobrar nenhum vínculo dela.

## 3. Stack [Decidido]

- **Backend**: Java 21, **Spring Boot 4.1** (Spring Framework 7, Hibernate 7), Maven. O Boot 3.5 saiu do suporte open source em 30/06/2026.
- Spring Web MVC, Spring Data JPA, Bean Validation, Actuator (health).
- PostgreSQL 17, Flyway (`ddl-auto=validate`), extensão `unaccent` para buscas.
- springdoc-openapi (Swagger).
- JUnit 5, AssertJ, Mockito, Testcontainers.
- Docker Compose: só o Postgres por padrão; a aplicação no profile `app`. Credenciais por variáveis de ambiente, com `.env.example`.
- **Sem Lombok e sem MapStruct**: entidades com construtores e métodos de negócio, mapeamento escrito à mão.
- Erros no padrão `ProblemDetail` (RFC 9457) com `type` `urn:ministryhub:problem:<tipo>`.
- CI no GitHub Actions rodando `./mvnw verify`.
- **Frontend**: Angular, repositório separado.

## 4. Arquitetura [Decidido]

- **Reescrita** sobre o protótipo: o código antigo (`Usuario`, `Integrante`, `FuncaoMinisterio`) fica preservado na tag `v0-prototipo`; aproveitam-se só o `ProblemType` e o `GlobalExceptionHandler`, corrigidos.
- **Monólito modular por domínio**, com pacotes por feature (`ministerio`, `funcao`, `ministeriado`, `repertorio`, `escala`, `shared`) e, dentro de cada um, `api`, `application`, `domain` e `infra`.
- Módulos conversam por eventos quando um não deve depender do outro (ex.: `MinisterioCriado` cria funções e temas padrão na mesma transação).
- Nomes de domínio em português sem acento; termos técnicos em inglês.
- Controllers expõem DTOs (records), nunca entidades. Rotas com prefixo `/api/v1`.
- Regras de negócio nas entidades e nos serviços.
- Enums gravados como `STRING`. IDs `Long` (bigint identity). Auditoria `criadoEm` e `atualizadoEm` em todas as tabelas; `cadastradoPor` só com login.

## 5. Multi-tenancy [Decidido]

- **Banco único, schema compartilhado, coluna `ministerio_id`** nas tabelas por ministério.
- **O tenant é o ministério.**
- `@TenantId` do Hibernate e um `CurrentTenantIdentifierResolver`.
- Até existir login, o tenant vem do cabeçalho `X-Ministerio-Id`. Com o JWT, passa a vir do token.
- Cabeçalho ausente ou inválido em rota por ministério → 400; ministério inexistente → 404.
- **Fechado por padrão**: sem tenant, o resolver devolve um sentinela que não casa com nenhuma linha. O modo "root" do Hibernate não é usado.
- Ministério inativo: leituras permitidas, escritas → 409.
- Só duas consultas atravessam ministérios, ambas em SQL nativo e devolvendo o mínimo: `PessoaRepository.contarMinisteriados` (um número, para as regras da `Pessoa` global) e `ConflitoHorarioEntreMinisteriosConsulta` (sim ou não por pessoa, para o aviso de conflito). Uma terceira precisa de motivo registrado no [ADR 0002](adr/0002-multi-tenancy-coluna-ministerio-id.md).
- Alternativas descartadas: banco por ministério e schema por ministério.

## 6. Modelo de dados [Decidido]

| Entidade | Escopo | Campos |
|---|---|---|
| `Ministerio` | global (tenant) | id, nome (não único), status (`ATIVO`/`INATIVO`) |
| `Pessoa` | global | id, nome, email (obrigatório, único, normalizado) |
| `Ministeriado` | por ministério | id, ministerioId, pessoaId, status, dataEntrada, observacoes |
| `Funcao` | por ministério | id, ministerioId, nome, tipo (`VOZ`/`INSTRUMENTO`/`OUTRO`), ativa |
| `MinisteriadoFuncao` | por ministério | id, ministerioId, ministeriadoId, funcaoId, tipoMinisteriado (`SERVO`/`PREPARACAO`) |
| `Tema` (antes `MomentoLiturgico`) | por ministério | id, nome, ordem, ativo |
| `Musica` | por ministério | id, titulo, artista, tomOriginal, linkCifra, linkReferencia, observacoes, ativa, temas |
| `TomVocalista` | por ministério | id, musicaId, ministeriadoId, tom |
| `Escala` | por ministério | id, titulo, inicio, fim, local, observacoes, status (`RASCUNHO`/`PUBLICADA`/`CANCELADA`) |
| `EscalaIntegrante` | por ministério | id, escalaId, ministeriadoId, funcoes, confirmacao (`PENDENTE`/`CONFIRMADO`/`RECUSADO`), confirmacaoOrigem, confirmacaoEm, motivoRecusa |
| `EscalaMusica` | por ministério | id, escalaId, musicaId, ordem, temaId, tom, vocalistaId |
| `Usuario` | global (pós-MVP 1) | id, pessoaId, email do login (o mesmo da `Pessoa`) |
| `UsuarioMinisterio` | por ministério (pós-MVP 1) | usuarioId, ministerioId, papel (`COORDENADOR`/`MINISTERIADO`) |

**Restrições únicas:** `Pessoa.email`; `Ministeriado (ministerio_id, pessoa_id)`; `Funcao (ministerio_id, lower(nome))`; `MinisteriadoFuncao (ministeriado_id, funcao_id)`; `Tema (ministerio_id, lower(nome))`; `Musica` (ministério + título + artista, sem caixa e acentos); `TomVocalista (musica_id, ministeriado_id)`; `EscalaIntegrante (escala_id, ministeriado_id)`; `EscalaMusica (escala_id, ordem)`.

**Decisões de modelagem:**
- `tipoMinisteriado` fica em `MinisteriadoFuncao`, porque a mesma pessoa pode ser servo numa função e estar em preparação em outra. Por isso `MinisteriadoFuncao` é entidade própria, e `Ministeriado` usa `@OneToMany(cascade = ALL, orphanRemoval = true)`.
- `Pessoa` é global; `Ministeriado` é o vínculo com um ministério.
- Sem telefone; o e-mail identifica a pessoa entre ministérios.
- Funções e temas como tabela, não enum.
- Sem flag `can_delete`: a possibilidade de excluir é calculada na hora (`exists`), com FKs `ON DELETE RESTRICT` como rede de segurança.
- `Tom` é um value object (`^[A-G](#|b)?m?$`), normalizado e gravado como texto.
- `Escala` é a raiz do agregado de integrantes e músicas. Uma pessoa aparece uma vez por escala, com uma ou mais funções; a confirmação é por integrante.

## 7. Regras de negócio [Decidido]

### Ministério
1. Sem exclusão: só inativar. Nome não é único.
2. Sem listagem de todos os ministérios até o login. Até lá, qualquer um cria; com login, quem cria vira `COORDENADOR`.
3. Funções e temas padrão criados junto com o ministério.

### Ministeriado
1. Nome, e-mail e pelo menos uma função são obrigatórios.
2. Ministeriado inativo não pode ser escalado, mas continua no histórico. Pode ser reativado, mantendo as funções.
3. Ministeriado vinculado a alguma escala não pode ser excluído; a listagem devolve `podeExcluir`.
4. E-mail normalizado (sem espaços nas pontas, minúsculas) antes de validar, salvar e buscar.
5. Se já existir uma `Pessoa` com o e-mail, o ministeriado é ligado a ela (é assim que se sabe se a pessoa já existe); senão, cria-se uma nova.
6. Se a pessoa já existe com outro nome, mantém-se o nome salvo.
7. Pessoa que já é ministeriado do mesmo ministério → 409.
8. Nome e e-mail da pessoa só podem ser editados se ela estiver em um único ministério; senão → 409. Trocar para e-mail de outra pessoa → 409. Com login, só a própria pessoa edita.
9. A resposta nunca revela os outros ministérios da pessoa.
10. A função vinculada tem que ser do mesmo ministério e estar ativa.
11. Excluir o ministeriado remove as funções e os tons dele; a `Pessoa` só é apagada se não sobrar nenhum vínculo.
12. O `PUT` substitui a lista inteira de funções (mínimo uma); vínculo existente com função desativada é mantido.
13. `dataEntrada` opcional (hoje, se ausente); `observacoes` ≤ 500; paginação 20 por padrão, máximo 100, por nome; busca por nome sem caixa e acentos.
14. Só o coordenador do ministério cria, edita e inativa (aplicado com o login).

### Função
1. Função em uso não é excluída, só desativada.
2. Nome obrigatório e único por ministério (sem caixa e espaços nas pontas).
3. Função desativada não entra em novos vínculos; os existentes continuam.
4. Padrão: Voz (`VOZ`), Violão, Teclado, Baixo, Bateria e Guitarra (`INSTRUMENTO`).

### Repertório
1. Sem letras, só links (cifra e referência, `http`/`https`).
2. Música não se repete no ministério (título + artista, sem caixa e acentos).
3. Tom por vocalista só para ministeriado ativo com função de voz.
4. Música e tema em uso não são excluídos, só desativados.
5. Temas padrão de um ministério novo: Adoração, Cura e Libertação, Avivamento, Espírito Santo, Conversão, Missão/Envio, Perdão/Misericórdia, Marianas. Até os ajustes pós-MVP 1 eram os 13 momentos litúrgicos (Entrada, Glória, Comunhão...), que os ministérios já criados mantêm.

### Escala
1. Integrante precisa ser ministeriado ativo, escalado só em funções que são dele e estão ativas.
2. Tom da música na escala: o informado, senão o do vocalista, senão o original.
3. Nasce em rascunho; publicar exige pelo menos um integrante. Só rascunho é excluído; publicada é cancelada.
4. Escala já realizada é somente leitura, exceto confirmação e observações.
5. Confirmação registrada pelo coordenador (`CONFIRMADO`, `RECUSADO` com motivo, ou `PENDENTE`), com origem e data.
6. Avisos (não bloqueiam): conflito de horário no ministério, conflito em outro ministério (sem detalhes), função só com `PREPARACAO`, integrante que recusou, ministeriado inativo.

## 8. Endpoints [Decidido]

Prefixo `/api/v1`. Rotas por ministério exigem `X-Ministerio-Id`. Lista completa e corpos nas specs.

- Globais: `POST /ministerios`, `GET /ministerios/{id}`, `PUT /ministerios/{id}`, `PATCH /ministerios/{id}/status`.
- Por ministério: `/funcoes`, `/ministeriados`, `/temas`, `/musicas` (com `/tons/{ministeriadoId}` e `/execucoes`), `/escalas` (com `/publicar`, `/cancelar`, `/integrantes`, `/integrantes/{id}/confirmacao`, `/musicas`).
- Códigos: 201, 200, 204, 400 (validação), 404, 409 (conflito de regra de negócio).

## 9. Testes obrigatórios [Decidido]

- Unitários das regras de negócio.
- Integração com Testcontainers em toda etapa, com **teste de isolamento obrigatório para toda entidade por ministério**.
- Casos mínimos por etapa listados em cada spec.

## 10. Como desenvolver com o agente [Decidido]

- `CLAUDE.md` na raiz com o contexto e as regras.
- Uma etapa por vez, cada uma numa branch e num PR, com CI verde e revisão do Matheus antes do merge:
  1. base (estrutura, Docker, Flyway, erros, CI);
  2. multi-tenancy;
  3. `Ministerio`;
  4. `Funcao`;
  5. `Pessoa`, `Ministeriado` e `MinisteriadoFuncao`;
  6. repertório;
  7. escala e confirmação;
  8. documentação;
  9. frontend Angular (repositório separado; spec em [`specs/etapa-9-frontend.md`](specs/etapa-9-frontend.md)).
- Etapas 1 a 7 entregues em 04/12/2026 (PRs #3 a #9); a 8 fecha o backend do MVP 1.
- ADRs em `docs/adr/` (0001 a 0011).
- O Matheus revisa linha a linha o núcleo Java.

## 11. Pendências e adiados

- **Login, perfis e autorização** [Adiado, pós-MVP 1]: Spring Security com JWT próprio (access 15 min, refresh em cookie httpOnly); papel por ministério; tenant vindo do token.
- **Convite do ministeriado** [Adiado, pós-MVP 1]: link por e-mail para definir a senha (Mailpit local, serviço gratuito em produção).
- **Confirmação pelo próprio escalado** [Adiado, pós-MVP 1]: por link ou app.
- **Agenda** [Adiado, pós-MVP 1]: link `.ics`, sem OAuth.
- **Frontend** [Decidido]: grupo 5 aprovado em 04/12/2026 (Angular 22, Material, mobile-first); escopo das telas na [spec da etapa 9](specs/etapa-9-frontend.md).
- **Hospedagem** [Decidido em 29/12/2026]: Cloud Run e Neon como teste, com senha de entrada até o login; Railway depois ([ADR 0011](adr/0011-hospedagem-cloud-run-e-neon.md), passos em [`publicacao.md`](publicacao.md)).

---

## 12. MinistryAudio (MVP 2)

**Arquitetura** [Decidido]:
- O Java (MinistryHub) orquestra, o worker Python (Demucs) processa e o navegador transpõe.
- Comunicação por **fila**, com o worker buscando os jobs (pull): RabbitMQ local, SQS depois.
- Armazenamento compatível com S3: MinIO local, depois S3 ou Cloudflare R2.
- Contrato de mensagens versionado (`schemaVersion`), estados `PENDENTE → PROCESSANDO → CONCLUIDO/FALHOU`, até 3 tentativas e DLQ.

**Resultados da Fase 0 (validação):**
- `htdemucs` com 4 faixas funcionou bem para voz, bateria e baixo.
- Violão e teclado vazam um no outro, e o modelo de 6 faixas não resolveu.
- A voz isolada ainda tem um pouco de instrumento no fundo. Ações sugeridas: `htdemucs_ft`, `--shifts` e modelos especializados.
- A transposição com SoundTouchJS ficou boa em ±2 semitons; nos extremos, a voz perde naturalidade.

**ADR-001** [Decidido, aplicado no MVP 2]:
- Padrão de 4 faixas, com a faixa "outros" apresentada como "Harmonia (violão + teclado)".
- Modo de 6 faixas fora do MVP 2, ou com o rótulo "experimental".
- Transposição no navegador com SoundTouchJS e aviso a partir de ±3 semitons.

**Rubber Band** (preservação de formantes): adiado. [Decidido]

**Funcionalidades:** separação em 4 (ou 6, experimental) faixas, transposição, velocidade, upload unitário em MP3, WAV, FLAC ou M4A até 100 MB.

**Ajustes** [Adiado, detalhar na spec do MVP 2]: limite de duração, conversão para MP3 e descarte do original, player multifaixa (mudo, solo, volume), status do processamento, loop A-B básico, deduplicação por hash.

**Geração de 2ª e 3ª voz** [Adiado, pós-MVP 2]: transcrever a melodia (pYIN ou Basic Pitch), cifra alinhada ao tempo, vozes por regras de harmonia escolhidas por programação dinâmica; entrega em MIDI, partitura e guia sintetizado.

**Hospedagem e custo do MinistryAudio** [Pendente] (a do MinistryHub está no ADR 0011):
- Custo zero: VM gratuita da Oracle, Neon (PostgreSQL) e R2.
- Mais tranquilo: API no Railway ou Fly.io (~US$ 5–10/mês), Neon, R2 e worker no PC ou no Replicate.
- Upload só pelo coordenador no começo; aberto a todos depois do login, com limites e retenção.
- Mobile: PWA primeiro; app nativo depois (Android, com Capacitor).

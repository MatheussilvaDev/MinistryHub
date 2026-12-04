# Spec — Etapa 7: Escala e confirmação de presença

> Status: **entregue** no [PR #9](https://github.com/matheussilvadev/ministryhub/pull/9), mergeado em 04/12/2026. Decisões: grupo 4, item 6, e a forma de confirmação sem login (03/12/2026): **o coordenador registra** a confirmação de cada escalado. O modelo já guarda a origem, para que um link por e-mail ou o login entrem depois sem migração.
> Branch: `claude/project-thread-9bc3h7` · Depende da etapa 6.

## Objetivo

Montar a escala de cada evento (quem serve, em qual função, e quais músicas, em que ordem e tom), avisar o coordenador sobre conflitos e lacunas, e registrar quem confirmou presença. A escala é o elo entre ministeriados, repertório e, no futuro, o MinistryAudio.

## Modelo

Todas **por ministério** (`@TenantId`), com auditoria. Migration `V7__escala.sql`.

| Entidade | Campos | Restrições |
|---|---|---|
| `Escala` | `id`, `titulo` (ex.: "Missa de domingo 19h", 2 a 120), `inicio`, `fim` (`OffsetDateTime`, gravados `timestamptz`), `local` (opcional, ≤ 120), `observacoes` (≤ 500), `status` (`RASCUNHO`, `PUBLICADA`, `CANCELADA`) | `fim > inicio`, duração ≤ 24 h; índice em `(ministerio_id, inicio)` |
| `EscalaIntegrante` | `id`, `escala`, `ministeriado`, `funcoes` (`@ManyToMany` com `Funcao`, tabela `escala_integrante_funcao`), `confirmacao` (`PENDENTE`, `CONFIRMADO`, `RECUSADO`), `confirmacaoOrigem` (`COORDENADOR`; reservados para o futuro: `LINK`, `APP`), `confirmacaoEm`, `motivoRecusa` (≤ 200) | único `(escala_id, ministeriado_id)` |
| `EscalaMusica` | `id`, `escala`, `musica`, `ordem` (int ≥ 1), `momento` (`MomentoLiturgico`, opcional), `tom` (`Tom`), `vocalista` (`Ministeriado`, opcional) | único `(escala_id, ordem)` |

`Escala` é a raiz do agregado: integrantes e músicas são alterados só por métodos dela (`adicionarIntegrante`, `removerIntegrante`, `definirMusicas`, `publicar`, `cancelar`, `registrarConfirmacao`), com `cascade = ALL, orphanRemoval = true`.

Uma pessoa aparece uma vez por escala, podendo ter mais de uma função (ex.: voz e violão). Por isso a confirmação é por integrante, não por função.

## Regras

### Montagem
1. O integrante tem que ser ministeriado `ATIVO` do ministério, e **cada função informada tem que estar entre as funções dele** (`MinisteriadoFuncao`) e estar ativa → senão **409**.
2. A música tem que ser do ministério e estar ativa; o momento, se informado, também.
3. **Tom da música na escala**: se não for informado, usa o tom do vocalista (`TomVocalista`) quando houver vocalista com tom cadastrado; senão o `tomOriginal`; senão fica vazio.
4. O vocalista, se informado, tem que ser integrante da escala com alguma função do tipo `VOZ` → senão **409**.
5. `PUT /escalas/{id}/musicas` substitui a lista inteira; as ordens são 1..n sem buracos (o servidor renumera pela posição na lista).

### Ciclo de vida
6. Nasce `RASCUNHO`. **Publicar** exige pelo menos um integrante → senão **409**.
7. Só escala em `RASCUNHO` pode ser **excluída**; publicada é **cancelada** (`CANCELADA`), para manter o histórico.
8. Escala cujo `fim` já passou fica **somente leitura**, exceto confirmação e observações → **409** "Escala já realizada não pode ser alterada."
9. Escala cancelada não aceita alterações.

### Confirmação (sem login)
10. O coordenador registra a confirmação de cada integrante: `CONFIRMADO` ou `RECUSADO` (com motivo opcional), ou volta para `PENDENTE`. Grava `confirmacaoOrigem = COORDENADOR` e `confirmacaoEm = agora`.
11. Todo integrante novo nasce `PENDENTE`; adicionar ou remover alguém não muda a confirmação dos demais.

### Avisos (não bloqueiam; calculados na hora e devolvidos no campo `avisos`)
12. **Conflito de horário no mesmo ministério**: o ministeriado está em outra escala não cancelada que se sobrepõe a esta. O aviso cita a outra escala (id, título, início).
13. **Conflito de horário em outro ministério**: a mesma `Pessoa` está, como ministeriado de outro ministério, numa escala não cancelada que se sobrepõe. O aviso diz só "Esta pessoa já está escalada em outro compromisso neste horário.", **sem revelar o ministério nem a escala**.
    - Junto com `PessoaRepository.contarMinisteriados` (etapa 5), é uma das duas consultas que atravessam ministérios. Fica isolada num componente (`ConflitoHorarioEntreMinisteriosConsulta`) com SQL nativo que devolve apenas um booleano por pessoa, e tem teste próprio garantindo que nenhum dado do outro ministério sai dali. Registrar no ADR 0010.
14. **Função só com gente em preparação**: para cada função presente na escala, se todos os integrantes nela forem `PREPARACAO` naquela função → aviso "A função {nome} está só com ministeriados em preparação."
15. **Integrante recusou**: aviso listando quem recusou (ajuda a buscar substituto).

### Integrações com etapas anteriores
16. Substituir o `VinculoEscalaVerificador` (etapa 5) pela consulta real: ministeriado que aparece em qualquer escala (exceto rascunhos excluídos) não pode ser excluído.
17. Substituir o `MusicaUsoVerificador` (etapa 6) pela consulta real.
18. Inativar um ministeriado **não** o remove de escalas futuras automaticamente; a escala mostra o aviso "Ministeriado inativo" para o coordenador decidir.

## Endpoints (por ministério, cabeçalho `X-Ministerio-Id`)

```
GET    /api/v1/escalas?de=&ate=&status=&ministeriadoId=&page=&size=
GET    /api/v1/escalas/{id}
POST   /api/v1/escalas                                   { titulo, inicio, fim, local, observacoes }
PUT    /api/v1/escalas/{id}                              (mesmos campos)
DELETE /api/v1/escalas/{id}                              (só RASCUNHO)
POST   /api/v1/escalas/{id}/publicar
POST   /api/v1/escalas/{id}/cancelar

POST   /api/v1/escalas/{id}/integrantes                  { ministeriadoId, funcaoIds: [] }
PUT    /api/v1/escalas/{id}/integrantes/{integranteId}   { funcaoIds: [] }
DELETE /api/v1/escalas/{id}/integrantes/{integranteId}
PATCH  /api/v1/escalas/{id}/integrantes/{integranteId}/confirmacao
                                                         { status: "CONFIRMADO" | "RECUSADO" | "PENDENTE", motivo }

PUT    /api/v1/escalas/{id}/musicas                      [ { musicaId, momentoId, tom, vocalistaId } ]

GET    /api/v1/musicas/{id}/execucoes?page=&size=        histórico: escalas publicadas já realizadas com essa música
```

- Listagem ordenada por `inicio`; `de`/`ate` filtram por data (padrão: de hoje em diante).
- Datas em ISO-8601 com offset (`2026-12-07T19:00:00-03:00`). O fuso de referência do ministério é `America/Sao_Paulo` por enquanto.

### `EscalaResponse`

```json
{
  "id": 31,
  "titulo": "Missa de domingo 19h",
  "inicio": "2026-12-07T19:00:00-03:00",
  "fim": "2026-12-07T20:30:00-03:00",
  "local": "Matriz",
  "status": "PUBLICADA",
  "integrantes": [
    {
      "id": 90, "ministeriadoId": 10, "nome": "Maria Silva",
      "funcoes": [ { "id": 1, "nome": "Voz", "tipoMinisteriado": "SERVO" } ],
      "confirmacao": "CONFIRMADO", "confirmacaoOrigem": "COORDENADOR", "confirmacaoEm": "2026-12-03T22:10:00Z"
    }
  ],
  "musicas": [
    { "ordem": 1, "musicaId": 5, "titulo": "Ruah", "momento": "Entrada", "tom": "D", "vocalista": "Maria Silva", "linkCifra": "https://..." }
  ],
  "avisos": [
    { "tipo": "FUNCAO_SO_PREPARACAO", "mensagem": "A função Bateria está só com ministeriados em preparação.", "funcaoId": 5 }
  ]
}
```

Tipos de aviso: `CONFLITO_HORARIO`, `CONFLITO_HORARIO_OUTRO_MINISTERIO`, `FUNCAO_SO_PREPARACAO`, `INTEGRANTE_RECUSOU`, `MINISTERIADO_INATIVO`.

## Testes

Unitários: regras do agregado `Escala` (publicar sem integrante, alterar escala passada, cancelada, renumeração de músicas, tom padrão) e cálculo dos avisos.

Integração:
1. Fluxo completo: criar, adicionar integrantes, definir músicas, publicar, registrar confirmações.
2. Integrante com função que não é dele → 409; ministeriado inativo → 409.
3. Vocalista sem função de voz → 409; tom padrão vindo do `TomVocalista`.
4. Conflito no mesmo ministério → aviso com a outra escala.
5. **Conflito em outro ministério** → aviso genérico; a resposta não contém id, título nem nome do outro ministério.
6. Aviso de função só com `PREPARACAO`.
7. Excluir escala publicada → 409; cancelar → 200.
8. Alterar integrantes de escala já realizada → 409; confirmação continua permitida.
9. Excluir ministeriado ou música usados em escala → 409 (verificadores reais).
10. Histórico de execuções da música.
11. **Isolamento**: B não lê, não altera, não publica, não confirma escala de A; B não escala ministeriado de A nem usa música de A.

## Decisões tomadas na execução

- **Escala realizada** é a que tem `fim <= agora`. Nela, o `PUT` só aceita mudar as observações (os outros campos precisam vir iguais) → senão **409** "Escala já realizada não pode ser alterada."; publicar e cancelar também dão 409. A confirmação continua permitida. A resposta traz `realizada: true`.
- **Ciclo de vida**: publicar ou cancelar de novo não muda nada (200). Cancelar rascunho → **409** "Escala em rascunho não é cancelada. Exclua-a."; excluir publicada ou cancelada → **409** "Só escala em rascunho pode ser excluída. Cancele-a.". Rascunho pode ser excluído mesmo depois da data. Escala cancelada não aceita nada, nem confirmação → **409** "Escala cancelada não pode ser alterada.".
- **Integrante**: ministeriado de outro ministério ou inexistente → **409** "Ministeriado {id} não encontrado." (vem no corpo); função idem → "Função {id} não encontrada."; função que não é dele → "A função {nome} não é deste ministeriado."; desativada → "A função {nome} está desativada e não pode ser escalada."; repetido → "Este ministeriado já está na escala.". Na troca de funções (`PUT`), as que ele já tinha na escala continuam valendo mesmo desativadas ou tiradas do ministeriado depois, e um integrante inativo pode ter as funções trocadas (o aviso fica com o coordenador). Integrante que não é da escala → **404** "Integrante não encontrado nesta escala.".
- **Vocalista**: precisa ser integrante com alguma função de voz **nesta escala** → senão **409**. Enquanto canta alguma música, não sai da escala nem perde a voz → **409** "Este integrante é vocalista de uma música da escala. Troque o vocalista antes.".
- **Músicas**: música e momento desativados não entram; os que já estavam na escala continuam (mesma regra das funções do ministeriado e dos momentos da música). Música ou momento de outro ministério → **409** "Música {id} não encontrada." / "Momento {id} não encontrado.". Até 50 músicas; lista vazia tira todas. As linhas são reaproveitadas pela posição (ver ADR 0010).
- **Confirmação**: o motivo só é guardado na recusa (até 200 caracteres); com outro status, é apagado.
- **Respostas**: as rotas de integrantes, músicas, publicar, cancelar e confirmação devolvem a escala inteira (200), com os avisos recalculados; `DELETE` de integrante devolve 204. A listagem devolve um resumo (sem integrantes, músicas e avisos). Datas saem sempre no fuso `-03:00`.
- **Avisos**: escala cancelada não tem avisos. Conflito no mesmo ministério considera rascunhos e publicadas; encostar (uma termina às 19h, outra começa às 19h) não é conflito. O aviso de conflito traz `escalaId` da outra escala; o de outro ministério, só o `ministeriadoId` daqui. `FUNCAO_SO_PREPARACAO` usa o tipo atual do ministeriado na função.
- **Integrações**: `VinculoEscalaVerificador` e `MusicaUsoVerificador` agora são implementados no módulo `escala`, e as versões temporárias saíram. Momento usado numa escala também não é excluído (nova porta `MomentoUsoVerificador`). Função usada só em escala fica com a FK como rede de segurança (409 genérico; ver ADR 0010).
- **Histórico** (`/musicas/{id}/execucoes`): escalas publicadas com `fim <= agora`, da mais recente para a mais antiga; música de outro ministério → 404.

## Critérios de aceite

- [x] Testes acima passam no CI.
- [x] A consulta entre ministérios está isolada e testada.
- [x] ADR 0010 escrito.

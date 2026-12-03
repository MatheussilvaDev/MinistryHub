# Spec — Etapa 6: Repertório

> Status: **pronta para execução**. Decisões: grupo 4, item 5 (aprovado em 03/12/2026).
> Branch: `etapa-6/repertorio` · Depende da etapa 5.

## Objetivo

Cada ministério mantém seu repertório: as músicas que canta, em que momento litúrgico, com o tom original e o tom de cada vocalista, e os links de cifra e referência. **A letra não fica guardada** (só links), para evitar problemas de direito autoral.

O histórico de execuções não é cadastrado: ele sai das escalas (etapa 7).

## Modelo

Todas **por ministério** (`@TenantId`), com auditoria.

| Entidade | Campos | Restrições |
|---|---|---|
| `MomentoLiturgico` | `id`, `nome` (2 a 60), `ordem` (int, para ordenar na tela), `ativo` | único `(ministerio_id, lower(nome))` |
| `Musica` | `id`, `titulo` (1 a 150), `artista` (opcional, ≤ 120), `tomOriginal` (`Tom`, opcional), `linkCifra` (URL, opcional), `linkReferencia` (URL, opcional), `observacoes` (≤ 500), `ativa`, `momentos` (`@ManyToMany` com `MomentoLiturgico`, tabela `musica_momento`) | único `(ministerio_id, unaccent(lower(titulo)), unaccent(lower(coalesce(artista,''))))` |
| `TomVocalista` | `id`, `musica`, `ministeriado`, `tom` (`Tom`) | único `(musica_id, ministeriado_id)` |

Migrations: `V6__repertorio.sql` (as três tabelas e `musica_momento`).

`@ManyToMany` simples serve para `musica_momento` porque o vínculo não tem atributos (diferente de `MinisteriadoFuncao`). Registrar isso no ADR 0009.

### Value object `Tom`

- Aceita a nota (`C`, `D`, `E`, `F`, `G`, `A`, `B`), um acidente opcional (`#` ou `b`) e `m` opcional para menor. Regex: `^[A-G](#|b)?m?$`.
- Normaliza a entrada (`"c#m"` → `"C#m"`, espaços removidos). Inválido → 400.
- Gravado como texto (`varchar(4)`) via `AttributeConverter`.
- Não converte enarmônicos (`C#` e `Db` são guardados como digitados).

## Regras

1. Título obrigatório. A mesma música (título + artista, sem diferenciar maiúsculas e acentos) não se repete no ministério → **409**.
2. Links, quando informados, precisam ser URLs `http` ou `https` válidas → senão **400**.
3. Momentos litúrgicos vinculados têm que ser do mesmo ministério e estar ativos (função de outro ministério é tratada como inexistente).
4. **Tom por vocalista**: o ministeriado tem que ser do mesmo ministério, estar `ATIVO` e ter alguma função do tipo `VOZ` → senão **409** "Este ministeriado não tem função de voz."
5. **Exclusão de música**: música usada em alguma escala **não é excluída** (409), só desativada. Porta `MusicaUsoVerificador` com implementação temporária que retorna `false`; a etapa 7 troca pela consulta real. Os tons por vocalista são excluídos junto.
6. Música desativada não pode entrar em novas escalas (verificado na etapa 7) e some da busca padrão (`ativa=true` por padrão no filtro).
7. **Momentos padrão** criados com o ministério, pelo mesmo listener de `MinisterioCriado` usado nas funções (ou um listener próprio no módulo `repertorio`):
   Entrada, Ato Penitencial, Glória, Salmo, Aclamação, Ofertório, Santo, Cordeiro, Comunhão, Ação de Graças, Final, Louvor, Adoração — com `ordem` nessa sequência. O ministério pode renomear, desativar e criar outros.
8. Momento em uso por alguma música não é excluído (409), só desativado.
9. Excluir o ministeriado (etapa 5) remove os tons por vocalista dele. Atualizar a regra de exclusão e o teste da etapa 5.

## Endpoints (por ministério, cabeçalho `X-Ministerio-Id`)

Momentos (mesmo formato das funções):
```
GET    /api/v1/momentos?ativo=
POST   /api/v1/momentos                 { "nome", "ordem" }
PUT    /api/v1/momentos/{id}
PATCH  /api/v1/momentos/{id}/status     { "ativo": false }
DELETE /api/v1/momentos/{id}
```

Músicas:
```
GET    /api/v1/musicas?busca=&momentoId=&ativa=true&page=&size=
GET    /api/v1/musicas/{id}
POST   /api/v1/musicas
PUT    /api/v1/musicas/{id}
PATCH  /api/v1/musicas/{id}/status      { "ativa": false }
DELETE /api/v1/musicas/{id}
```
- `busca` procura em título e artista, sem diferenciar maiúsculas e acentos.
- Paginação padrão 20, máximo 100, ordenada por título. Mesmo `PaginaResponse` da etapa 5.

Tons por vocalista:
```
PUT    /api/v1/musicas/{id}/tons/{ministeriadoId}   { "tom": "G" }   → cria ou atualiza (200)
DELETE /api/v1/musicas/{id}/tons/{ministeriadoId}                     → 204
```

### Corpo de `POST /musicas`

```json
{
  "titulo": "Ruah",
  "artista": "Ministério Amor e Adoração",
  "tomOriginal": "D",
  "linkCifra": "https://www.cifraclub.com.br/...",
  "linkReferencia": "https://www.youtube.com/watch?v=...",
  "observacoes": "Introdução só no teclado",
  "momentoIds": [12, 13]
}
```

### `MusicaResponse`

`id`, `titulo`, `artista`, `tomOriginal`, `linkCifra`, `linkReferencia`, `observacoes`, `ativa`, `momentos` (`id`, `nome`), `tonsVocalistas` (`ministeriadoId`, `nome`, `tom`), `podeExcluir`.

## Testes

Unitários: `Tom` (válidos, inválidos, normalização), regras do serviço.

Integração:
1. Ministério novo → momentos padrão criados, na ordem.
2. CRUD de música; duplicada com caixa/acentos diferentes → 409; mesma música em outro ministério → permitido.
3. Link inválido → 400; tom inválido (`H`, `C##`) → 400.
4. Momento de outro ministério ou inativo → recusado.
5. Tom por vocalista: ministeriado sem função de voz → 409; inativo → 409; atualizar tom existente → 200.
6. Busca `busca=gloria` encontra "Glória".
7. Exclusão com `MusicaUsoVerificador` = `true` → 409.
8. **Isolamento** de `MomentoLiturgico`, `Musica` e `TomVocalista`.

## Critérios de aceite

- [ ] Testes acima passam no CI.
- [ ] Nenhum campo de letra.
- [ ] ADR 0009 escrito.

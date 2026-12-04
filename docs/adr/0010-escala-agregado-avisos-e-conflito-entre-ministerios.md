# ADR 0010 — Escala como agregado, avisos calculados e conflito de horário entre ministérios

- **Status:** aceito
- **Data:** 04/12/2026
- **Etapa:** 7 (escala)

## Contexto

A escala junta tudo o que veio antes: ministeriados e funções (quem serve e em quê), repertório (o que se canta, em que tom) e, no futuro, o MinistryAudio. O coordenador monta, publica e acompanha quem confirmou; o sistema deve avisar sobre conflitos de horário e lacunas sem impedir a montagem. Não há login no MVP 1, então a confirmação é registrada pelo coordenador.

Duas dificuldades pedem uma decisão registrada:

1. Muitas regras dependem do estado da escala inteira (vocalista precisa ser integrante com voz; escala realizada só aceita confirmação; publicar exige integrante). Espalhadas em serviços, elas ficariam difíceis de seguir e de testar.
2. O aviso de conflito com **outro ministério** precisa olhar dados que o `@TenantId` esconde de propósito (ADR 0002), sem vazar nada desse outro ministério.

## Decisão

1. **`Escala` é a raiz do agregado.** `EscalaIntegrante` e `EscalaMusica` mudam só pelos métodos dela (`adicionarIntegrante`, `alterarFuncoesDoIntegrante`, `removerIntegrante`, `registrarConfirmacao`, `definirMusicas`, `publicar`, `cancelar`), com `cascade = ALL, orphanRemoval = true`. As três entidades têm `@TenantId` e FKs compostas `(id, ministerio_id)` para escala, ministeriado, música, momento e vocalista. As funções do integrante são um `@ManyToMany` simples (`escala_integrante_funcao`), como `musica_momento` no ADR 0009.
2. **"Agora" é parâmetro.** Os métodos do agregado recebem o instante atual do serviço (que usa o `Clock` da aplicação). Escala realizada é a que tem `fim <= agora`; as regras de tempo são testadas sem esperar o relógio.
3. **Músicas reaproveitam as linhas pela posição.** `(escala_id, ordem)` é único e o Hibernate grava `insert` antes de `delete`, então apagar e recriar a lista colidiria no índice. `definirMusicas` troca a música da linha 1, da 2..., insere no fim as posições novas e remove do fim as que sobram. A ordem de uma linha nunca muda. Não foi preciso restrição `DEFERRABLE`.
4. **Avisos são calculados, nunca gravados.** `AvisosDaEscala.calcular` é uma função pura que recebe a escala e o que veio do banco (conflitos no ministério, pessoas ocupadas fora dele) e devolve a lista. Escala cancelada não tem avisos. A listagem de escalas não traz avisos (seria uma consulta por linha); eles vêm no `GET /escalas/{id}` e nas respostas das alterações.
5. **Conflito entre ministérios isolado num componente.** `ConflitoHorarioEntreMinisteriosConsulta` faz SQL nativo com `JdbcClient` (uma consulta JPA seria filtrada pelo tenant) e devolve só o subconjunto das pessoas perguntadas que têm escala não cancelada sobreposta em **outro** ministério. Não há como sair dali id de escala, título, horário ou ministério. A mensagem do aviso é fixa: "Esta pessoa já está escalada em outro compromisso neste horário.".
6. **Confirmação com origem.** `confirmacaoOrigem` é `COORDENADOR` no MVP 1; `LINK` e `APP` já são aceitos pelo `CHECK` do banco, para a confirmação pelo próprio escalado entrar sem migration.
7. **Portas das etapas anteriores implementadas aqui.** `VinculoEscalaVerificador` (ministeriado), `MusicaUsoVerificador` e a nova `MomentoUsoVerificador` (repertório) são implementadas no módulo `escala`. `ministeriado` e `repertorio` continuam sem depender de `escala`; a dependência é só de `escala` para eles.

## Alternativas consideradas

- **Integrantes e músicas como recursos independentes**, com serviços próprios: mais simples por rota, mas as regras que cruzam os dois (vocalista, escala realizada) teriam de ser repetidas em cada serviço.
- **Gravar os avisos** numa tabela, atualizada a cada alteração: leitura mais barata, mas um conflito surge por mudança em *outra* escala (até de outro ministério), e manter a tabela em dia exigiria eventos espalhados. Calcular na leitura custa duas consultas por escala.
- **Conflito entre ministérios com modo root do Hibernate** ou uma sessão sem tenant: abriria toda a entidade `Escala` sem filtro para quem a usasse. SQL nativo num componente único deixa a exceção pequena e fácil de auditar.
- **Devolver no aviso "ocupado das 19h às 21h"**: ajudaria o coordenador, mas revela a agenda da pessoa em outro ministério. Ficamos com o aviso genérico, como a spec pede.
- **Índice único `DEFERRABLE`** em `(escala_id, ordem)`, para poder apagar e recriar a lista: funciona no PostgreSQL, mas esconde a ordem de gravação do Hibernate atrás de uma particularidade do banco. Reaproveitar as linhas resolve na aplicação.

## Consequências

- Duas consultas atravessam ministérios, ambas em SQL nativo e devolvendo o mínimo: `PessoaRepository.contarMinisteriados` (um número) e `ConflitoHorarioEntreMinisteriosConsulta` (sim ou não por pessoa). Uma terceira precisa de motivo registrado no ADR 0002.
- `escala_integrante_funcao` não tem `ministerio_id`; o isolamento das funções do integrante é da aplicação (só funções buscadas no ministério e que são do próprio ministeriado) e do `EscalaIsolamentoTest`.
- Função usada só numa escala (o ministeriado perdeu a função depois) não tem checagem própria antes de excluir: a FK de `escala_integrante_funcao` barra, e a resposta é o 409 genérico "O registro está vinculado a outros dados.". Uma porta como as outras exigiria que `ministeriado` (dono da regra de função em uso hoje) conhecesse `escala`.
- O vocalista não sai da escala nem perde a voz enquanto canta alguma música dela (409); o coordenador troca o vocalista antes.
- Rascunho pode ser excluído mesmo depois da data (nunca foi publicado, não é histórico); publicada só é cancelada.

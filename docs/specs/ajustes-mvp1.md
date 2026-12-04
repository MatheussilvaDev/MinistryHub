# Ajustes pós-MVP 1

**Status:** em andamento · **Repositórios:** `ministryhub` (backend) e `ministryhub-web` (frontend)

## Objetivo

O Matheus testou o MVP 1 no celular (04/12/2026) e listou ajustes. Esta spec registra as decisões tomadas sobre cada um e como o trabalho foi dividido. O plano completo, com as alternativas de cada decisão, foi aprovado na conversa do projeto em 04/12/2026.

## Decisões

| # | Ajuste | Decisão |
|---|--------|---------|
| D1 | Campos de data vazios viravam "hoje" sem a pessoa ver | O formulário já abre com a data de hoje preenchida (entrada do ministeriado, escala nova); quem quiser outra data troca. Só frontend; a regra 13 (sem data de entrada = hoje) continua no backend. O filtro "De" das escalas continua: vazio = de hoje em diante. |
| D2 | "Momento litúrgico" passa a se chamar "Tema" | Renomear em tudo: telas, API (`/temas`, `temaIds`, `temaId`, `temas`, `tema`), código e banco (`V8__momentos_viram_temas.sql`, só troca de nomes). |
| D3 | Temas padrão | Cada ministério tem a própria lista de temas, como antes. Ministério novo nasce com 8: Adoração, Cura e Libertação, Avivamento, Espírito Santo, Conversão, Missão/Envio, Perdão/Misericórdia, Marianas. Os ministérios que já existem mantêm os 13 momentos de antes, agora como temas; o coordenador desativa os que não quiser. |
| D4 | Uma música pode ter mais de um tema | No repertório, a música já aceita vários temas. ⏳ Na escala, hoje cada música tem um tema opcional; a proposta é a escala mostrar os temas da música no repertório e deixar de escolher um. Aguarda confirmação, porque tirar a coluna `escala_musica.tema_id` apaga o tema já gravado nas escalas. |
| D5 | "Versões" da música por vocalista | Versão = tom por vocalista, que já existe. A seção "Tons dos vocalistas" aparece também no cadastro da música nova; os tons são gravados logo depois de criar a música. Sem tabela nova. |
| D6 | Tela de Início | Saudação "Olá!" com o nome do ministério (até existir login); escalas de hoje e dos próximos 7 dias; os avisos dessas escalas (conflito, recusa, função só preparação, ministeriado inativo), cada um levando à escala. Os avisos vêm do detalhe de cada escala (`GET /escalas/{id}`), sem mudança no backend: são poucas escalas por semana. Recados do coordenador ficam para depois do login. |
| D7 | Barra inferior | Início, Escalas, Repertório, Ministério. A tela Ministério tem o formulário dos dados e atalhos para Ministeriados, Funções e Temas. A tela "Mais" deixa de existir. |
| D8 | Menu lateral | Celular: botão no canto superior esquerdo abre a gaveta, e a barra inferior continua. Computador (a partir de 960 px): menu lateral sempre aberto, sem barra inferior. Itens: os 4 da barra mais Ministeriados, Funções, Temas e "Trocar de ministério". |
| D9 | Integração com Spotify, Deezer e Apple Music | Fora desta rodada. Trabalho futuro, com ADR própria quando chegar a vez. |
| D10 | Zoom nas páginas | Tirar só o zoom automático do iPhone ao tocar num campo: todo campo com letra de 16 px ou mais (o e2e confere). A pinça continua, por acessibilidade; o Safari do iPhone ignora o bloqueio da pinça de qualquer forma. |

## Divisão em PRs

1. **Front: tons dos vocalistas no cadastro (D5).** `ministryhub-web`.
2. **Back: spec e Temas (D2, D3).** Esta spec, a migration `V8`, a troca de nomes no código, nos testes e na documentação, e os 8 temas padrão.
3. **Front: navegação (D6, D7, D8, D10).** Barra nova, menu lateral, tela Ministério com atalhos, tela de Início e campos com 16 px.
4. **Front: Temas e datas (D1, D2).** Telas e chamadas usando `/temas` (depende do PR 2) e datas já preenchidas com hoje.
5. ⏳ **D4 na escala**, depois da confirmação.

## Critérios de aceite

- [ ] Nenhuma rota, campo, classe ou tabela com "momento" no backend, fora das migrations antigas (imutáveis) e dos textos que contam a história.
- [ ] Ministério novo nasce com os 8 temas, na ordem da lista; os existentes mantêm os seus.
- [ ] A migration `V8` só troca nomes: nenhum dado muda.
- [ ] Música nova já sai do cadastro com os tons dos vocalistas.
- [ ] Barra inferior com Início, Escalas, Repertório e Ministério; menu lateral no celular e no computador.
- [ ] Início mostra as escalas de hoje e dos próximos 7 dias, com os avisos.
- [ ] Nenhum campo com letra menor que 16 px no celular.
- [ ] Datas novas já aparecem preenchidas com hoje.

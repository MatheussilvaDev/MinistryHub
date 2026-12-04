# Spec — Etapa 9: Frontend Angular

> Status: **em revisão**. Decisões: grupo 4 (frontend Angular em repositório separado) e o grupo 5, abaixo (aprovado em 04/12/2026).
> Repositório: `MatheussilvaDev/ministryhub-web` (a criar) · Depende das etapas 1 a 8 (backend do MVP 1 completo).

## Objetivo

Dar ao coordenador do ministério uma interface web para tudo o que a API do MVP 1 já faz: escolher o ministério, cuidar de funções, momentos litúrgicos, ministeriados e repertório, e montar, publicar e acompanhar as escalas. O frontend não tem regra de negócio própria: as regras ficam no backend, e a tela mostra as mensagens que ele devolve.

Também é portfólio: o código precisa ser lido e revisado com a mesma facilidade do backend.

O coordenador vai usar o sistema **principalmente no celular**, muitas vezes na própria igreja, antes ou durante o ensaio. Por isso toda tela é desenhada primeiro para o celular e só depois ampliada para o computador.

## Decisões (grupo 5, aprovado em 04/12/2026)

| # | Tema | Decisão proposta |
|---|---|---|
| 1 | Repositório | `MatheussilvaDev/ministryhub-web`, público. Esta spec fica no backend; o repositório novo ganha `README.md` e `CLAUDE.md` próprios. |
| 2 | Versão | Angular 22 (suporte ativo até jun/2027). Componentes standalone, zoneless, signals, `OnPush` (padrão no 22). Sem NgModules. |
| 3 | Formulários | Signal Forms (estáveis no 22, integrados ao Material). |
| 4 | Componentes | Angular Material (Material 3) + CDK. |
| 5 | Cliente da API | Tipos gerados do `/v3/api-docs` com `openapi-typescript`, versionados em `src/app/api/schema.d.ts`; serviços escritos à mão com `HttpClient` e `httpResource`. |
| 6 | Ministério sem login | Tela inicial com "Criar ministério" e "Abrir ministério pelo código"; ministérios usados guardados no navegador; interceptor envia `X-Ministerio-Id`. |
| 7 | Ordem | Um PR por bloco: 9a base, 9b funções e momentos, 9c ministeriados, 9d repertório, 9e escalas. |
| 8 | Testes | Vitest (unitários de serviços e componentes) + Playwright (e2e do fluxo principal contra o backend real em Docker). |
| 9 | CORS e execução | Mesma origem: proxy do `ng serve` em dev e nginx no container. O backend não ganha configuração de CORS. Sem hospedagem no MVP 1. |
| 10 | Interface | **Mobile-first**: o uso principal é no celular (ver a seção abaixo). Português, datas pt-BR no fuso `America/Sao_Paulo`. |

## Stack

Angular 22, TypeScript 6, Angular Material 22 + CDK, Signal Forms, `HttpClient` com `httpResource`, Vitest, Playwright, ESLint (`angular-eslint`) e Prettier, npm, Node 22 LTS ou mais novo, Docker (nginx), GitHub Actions.

Fora: NgRx ou outra biblioteca de estado (signals bastam), Tailwind, SSR, i18n com mais de um idioma, PWA (fica para depois do MVP 1, ver `docs/decisoes.md`).

## Estrutura

Por feature, espelhando os módulos do backend:

```
src/app
├── app.config.ts, app.routes.ts
├── api             schema.d.ts (gerado), tipos de apoio (Pagina<T>, Problema)
├── core            interceptors (ministério, erros), MinisterioAtual, layout (shell, menu, seletor)
├── shared          componentes reutilizáveis (confirmação, estado vazio, paginação, chip de status), pipes de data
├── ministerio      tela inicial: criar e abrir ministério, dados do ministério
├── funcao
├── momento
├── ministeriado
├── repertorio
└── escala
```

Cada feature tem `*.routes.ts` (carregado sob demanda), um serviço de API (`FuncaoApi`, `EscalaApi`...) e as páginas. Componentes de página buscam dados; componentes de apresentação recebem `input()` e emitem `output()`.

### Convenções

- Nomes do domínio em português sem acento, como no backend (`Ministeriado`, `Funcao`); termos técnicos em inglês (`Component`, `Service`, `routes`).
- Tipos da API vêm sempre do `schema.d.ts` (ex.: `components['schemas']['FuncaoResponse']`), com apelidos em `api/`. Nada de interface escrita à mão que repita um DTO.
- Sem `any`. `strict` ligado no TypeScript e nos templates.
- Formulário só valida o que ajuda quem digita (obrigatório, tamanho, formato do tom). A regra de verdade é a do backend, e as mensagens dele aparecem no campo ou no topo do formulário.

## Mobile-first

- **Desenho a partir de 360 px de largura** (celulares Android comuns). Os estilos base são os do celular; `@media (min-width: ...)` só acrescenta coisas para telas maiores. Pontos de quebra: 600 px (tablet) e 960 px (computador), os mesmos do `BreakpointObserver` do CDK.
- **Navegação**: no celular, barra de navegação inferior fixa com os quatro destinos principais (Escalas, Ministeriados, Repertório, Mais) e o restante (funções, momentos, dados do ministério) em "Mais". A partir de 960 px, a barra inferior vira menu lateral fixo. A tela inicial depois de escolher o ministério é a lista de **próximas escalas**, que é o que o coordenador mais consulta.
- **Seletor de ministério**: no topo, como um botão com o nome do ministério que abre uma folha inferior (`MatBottomSheet`) com a lista.
- **Toque**: todo alvo tocável com pelo menos 48 × 48 px e espaço entre ações vizinhas. Ação principal de cada lista num botão flutuante (FAB) no canto inferior direito, ao alcance do polegar. Nada depende de passar o mouse (`hover`) para aparecer.
- **Listas em vez de tabelas**: no celular, cada item é um cartão ou linha de lista com o essencial (ex.: escala = título, dia e hora, status e quantos confirmaram); detalhes ficam na página do item. Tabelas só a partir de 960 px, e só se ajudarem.
- **Formulários**: um campo por linha, rótulos sempre visíveis, teclado certo para cada campo (`type="email"`, `inputmode`, `type="date"`/`datetime-local` nativos), botão de salvar fixo no fim da tela, sem rolagem horizontal. Diálogos curtos (confirmações, motivo da recusa) abrem como folha inferior no celular.
- **Escala no celular**: a página da escala tem abas (Integrantes, Músicas, Avisos), com o número de avisos no rótulo da aba. Confirmação de presença com um toque por integrante (botões Confirmado, Recusado e Pendente lado a lado). Reordenar músicas por arrastar com alça visível, e também por botões subir e descer, porque arrastar numa tela pequena é impreciso.
- **Filtros**: escondidos atrás de um botão "Filtros" que abre uma folha inferior; os filtros ativos aparecem como chips removíveis acima da lista.
- **Paginação**: "Carregar mais" no fim da lista, em vez de números de página.
- **Desempenho em rede móvel**: rotas por feature carregadas sob demanda; orçamento do bundle inicial em 500 kB (aviso) e 1 MB (erro) no `angular.json`; carregamento mostrado com esqueletos, não com tela branca.
- **Acessibilidade**: contraste AA do Material 3, rótulos em todos os botões só de ícone, tamanho de fonte respeitando a configuração do celular (unidades `rem`).
- **Fora do MVP 1**: instalar como app (PWA) e funcionar sem internet, já previstos em `docs/decisoes.md` para depois.

## Ministério atual (sem login)

- Rota `/` sem ministério selecionado: duas ações.
  - **Criar ministério** (`POST /ministerios`): pede o nome e mostra o código (id) criado, com o aviso de guardá-lo, porque não existe lista de ministérios.
  - **Abrir pelo código** (`GET /ministerios/{id}`): 404 vira "Ministério não encontrado."
- `MinisterioAtual` (serviço com signal) guarda o ministério escolhido e a lista dos já usados neste navegador (`localStorage`, chave `ministryhub.ministerios`, só id e nome). Um seletor no topo troca de ministério e permite "esquecer" um da lista.
- As rotas por ministério ficam sob `/m/:ministerioId/...`, para o link de uma tela abrir o ministério certo. Um guard carrega o ministério do `:ministerioId` e manda para `/` se ele não existir.
- Interceptor funcional acrescenta `X-Ministerio-Id` a toda chamada de `/api/v1/**`, menos `/api/v1/ministerios/**` (rotas globais).
- **Ministério inativo**: faixa fixa "Ministério inativo: só leitura", com botão para reativar (`PATCH /ministerios/{id}/status`); botões de escrita ficam desabilitados. Se uma escrita escapar, o 409 do backend aparece normalmente.
- Tela "Dados do ministério": renomear, inativar e reativar.

## Erros

- Interceptor de erros lê o `ProblemDetail` (`type`, `title`, `detail`, `errors`).
  - **400 com `errors`**: as mensagens vão para os campos do formulário (`errors.nome` → campo `nome`); o resto aparece no topo.
  - **404 e 409**: o `detail` aparece num snackbar (ou no formulário, se a tela pedir).
  - Sem conexão ou 5xx: "Não foi possível falar com o servidor. Tente de novo."
- A mensagem mostrada é sempre a do backend, em português. O frontend não reescreve mensagens.

## Telas

### 9a. Base

Projeto criado com o Angular CLI, layout mobile-first (barra superior com o ministério atual e o seletor, navegação inferior no celular e menu lateral a partir de 960 px), tela inicial do ministério, `MinisterioAtual`, interceptors, tratamento de erros, componentes compartilhados, `schema.d.ts` gerado, proxy de dev, Dockerfile com nginx, CI, `README.md` e `CLAUDE.md`.

### 9b. Funções e momentos litúrgicos

- **Funções** (`/m/:id/funcoes`): lista (filtro ativas/todas) com nome, tipo e status; criar e editar (nome, tipo); ativar e desativar; excluir (o 409 "em uso" aparece com a sugestão de desativar).
- **Momentos** (`/m/:id/momentos`): mesma tela, com a ordem.

### 9c. Ministeriados

- Lista paginada com busca por nome e filtros por função, status e tipo (`SERVO`/`PREPARACAO`).
- Cadastro e edição: nome, e-mail, data de entrada, observações e as funções, cada uma com o tipo. O 409 de "pessoa em mais de um ministério" ao mudar nome ou e-mail aparece no formulário.
- Ativar e inativar; excluir só quando `podeExcluir` for verdadeiro (senão o botão some e a dica sugere inativar).

### 9d. Repertório

- Lista paginada de músicas com busca (título e artista, sem acento no backend), filtro por momento e por ativas.
- Cadastro e edição: título, artista, tom original, link da cifra, link de referência, momentos e observações. Os links abrem em nova aba.
- Tons por vocalista: lista na página da música, com definir e remover (`PUT`/`DELETE /musicas/{id}/tons/{ministeriadoId}`), escolhendo entre os ministeriados com função de voz.
- Histórico de execuções (`GET /musicas/{id}/execucoes`), paginado, com link para cada escala.
- Ativar e desativar; excluir só com `podeExcluir`.

### 9e. Escalas

- **Lista** (`/m/:id/escalas`): próximas escalas por padrão (de hoje em diante), filtros por período, status e ministeriado. Cada item mostra título, data e hora, local e status.
- **Criar e editar**: título, início, fim, local e observações. Escala realizada (`realizada: true`) só deixa editar as observações.
- **Página da escala**:
  - **Avisos** em destaque no topo, um por linha, com ícone por tipo (`CONFLITO_HORARIO` com link para a outra escala; `CONFLITO_HORARIO_OUTRO_MINISTERIO` com a mensagem genérica, sem nada além do que a API manda; `FUNCAO_SO_PREPARACAO`; `INTEGRANTE_RECUSOU`; `MINISTERIADO_INATIVO`).
  - **Integrantes**: adicionar (escolher o ministeriado e, depois, as funções dele), trocar funções, remover. Cada integrante mostra as funções com o tipo (servo ou preparação) e a confirmação.
  - **Confirmação**: botões Confirmado, Recusado (com motivo opcional) e Pendente por integrante; mostra quando foi registrada.
  - **Músicas**: lista ordenada com momento, tom, vocalista e link da cifra; adicionar, remover e reordenar arrastando (CDK drag and drop) e salvar a lista inteira (`PUT /escalas/{id}/musicas`). O tom vazio fica a cargo do backend (tom do vocalista ou original).
  - **Ciclo de vida**: publicar (rascunho), cancelar (publicada), excluir (rascunho), com confirmação antes. Escala cancelada fica só leitura.

## Execução local e CORS

- **Dev**: `npm start` roda o `ng serve` com `proxy.conf.json` mandando `/api` para `http://localhost:8080`. O backend sobe como diz o README dele.
- **Container**: `Dockerfile` em dois estágios (build com Node, serve com nginx). O nginx serve o build e repassa `/api/` para o backend (`BACKEND_URL`, padrão `http://host.docker.internal:8080`). Um `docker-compose.yml` no repositório do frontend sobe o banco, o backend (imagem construída a partir do repositório do backend) e o frontend.
- Como o navegador sempre fala com a mesma origem, não há CORS. A pendência "preflight CORS sem cabeçalho" (etapa 2) deixa de existir no MVP 1 e só volta se um dia o frontend for servido de outro domínio. O backend não muda nesta etapa.
- Sem hospedagem pública: sem login, a API não deve ficar exposta (ver PRD, requisitos não funcionais).

## Geração dos tipos

- `npm run api:tipos` baixa `http://localhost:8080/v3/api-docs` e gera `src/app/api/schema.d.ts` com `openapi-typescript`. O arquivo é versionado.
- No CI, o job de e2e já sobe o backend; ele regera os tipos e falha se o `schema.d.ts` mudou (`git diff --exit-code`), para o frontend não ficar para trás do backend sem ninguém perceber.
- Para os tipos saírem certos, o backend marca no OpenAPI os campos obrigatórios e os que aceitam `null` (`CamposDosRecordsNaDocumentacao`, acrescentado no bloco 9a): todo componente de `record` é obrigatório, menos os `@Nullable`. Sem isso, o springdoc deixava todo campo de resposta opcional (`id?: number`).

## Testes

Unitários (Vitest, `TestBed`, `HttpTestingController`):
1. Interceptor de ministério: põe o cabeçalho nas rotas por ministério e não põe em `/ministerios/**`.
2. Interceptor de erros: `ProblemDetail` 400 com `errors` vira erros de campo; 409 mostra o `detail`; falha de rede mostra a mensagem genérica.
3. `MinisterioAtual`: escolher, trocar, esquecer, ler e gravar no `localStorage`.
4. Cada serviço de API: método, URL, parâmetros de filtro e paginação.
5. Componentes com regra de tela: formulário de ministeriado (funções e tipos), lista de músicas da escala (reordenar), avisos da escala (um item por tipo), faixa de ministério inativo.

E2e (Playwright, backend real via Docker Compose). Rodam em dois projetos do Playwright: **celular** (`devices['Pixel 7']`, o principal, e `devices['iPhone 14']`) e **computador** (1280 × 800). O fluxo principal tem que passar nos três:
1. Fluxo principal: criar ministério → ver as 6 funções e os 13 momentos padrão → cadastrar dois ministeriados → cadastrar música com tom do vocalista → criar escala → adicionar integrantes → definir músicas → publicar → registrar uma confirmação e uma recusa → ver o aviso de recusa.
2. Abrir ministério pelo código e trocar de ministério pelo seletor; os dados de um não aparecem no outro.
3. Ministério inativo: telas abrem, botões de escrita desabilitados.
4. Erro de regra: excluir função em uso mostra a mensagem do backend.
5. No celular, nenhuma tela tem rolagem horizontal (`scrollWidth <= clientWidth` conferido em cada rota visitada).

CI (GitHub Actions): lint, testes unitários, build de produção e, num job separado, e2e + conferência do `schema.d.ts`.

## Critérios de aceite

- [ ] Repositório `ministryhub-web` criado, com README (como rodar, prints das telas principais) e `CLAUDE.md`.
- [ ] Todas as rotas da API do MVP 1 têm tela (exceto as que só existem para a API, como `HEAD`).
- [ ] Testes unitários e e2e acima passam no CI.
- [ ] `schema.d.ts` em dia com o backend (conferido no CI).
- [ ] O fluxo do README do backend pode ser feito inteiro pela interface, no celular e no computador.
- [ ] Todas as telas seguem a seção Mobile-first; o Matheus usa o fluxo principal no próprio celular antes do merge do bloco 9e.
- [ ] Sem CORS no backend; o frontend roda pelo proxy em dev e pelo nginx no container.
- [ ] `docs/decisoes.md`, o PRD e o README do backend apontam para o repositório do frontend.

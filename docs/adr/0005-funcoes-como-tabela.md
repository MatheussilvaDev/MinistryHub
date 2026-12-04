# ADR 0005 — Funções (e momentos litúrgicos) como tabela por ministério, não enum

- **Status:** aceito
- **Data:** 03/12/2026 (decisão); registrado em 04/12/2026, na etapa 8
- **Etapa:** 4 (função)

## Contexto

O protótipo tinha um enum `FuncaoMinisterio` com os instrumentos e a voz. Funciona para um ministério, mas cada ministério tem seus instrumentos (flauta, cajón, "mesa de som"), e incluir um valor num enum exige nova versão da aplicação e uma migration para o `CHECK`.

O sistema ainda precisa de alguma classificação fixa, porque há regras que dependem dela: só quem tem função de **voz** pode ter tom de vocalista e ser vocalista na escala.

## Decisão

1. **`Funcao` é uma tabela por ministério** (`@TenantId`), com `nome`, `tipo` e `ativa`. O ministério cria, renomeia, desativa e exclui as próprias funções.
2. **O `tipo` é um enum** (`VOZ`, `INSTRUMENTO`, `OUTRO`): é a parte fixa, da qual as regras dependem.
3. **Nome único por ministério**, sem diferenciar maiúsculas e sem os espaços das pontas: o serviço confere antes (409) e o índice único `(ministerio_id, lower(nome))` é a rede de segurança.
4. **Funções padrão**: todo ministério nasce com Voz (`VOZ`), Violão, Teclado, Baixo, Bateria e Guitarra (`INSTRUMENTO`). Quem cria é o `FuncoesPadraoListener`, que ouve o evento `MinisterioCriado` na mesma transação; assim o módulo `ministerio` não depende de `funcao`.
5. Função desativada não entra em vínculos novos; os existentes continuam. Função em uso não é excluída (ver ADR 0006).
6. **Momentos litúrgicos seguem o mesmo desenho** (etapa 6): tabela por ministério, nome único, 13 padrões criados pelo `MomentosPadraoListener`.

## Alternativas consideradas

- **Enum** (o protótipo): validação pelo tipo e nenhuma tabela, mas uma função nova exige deploy, e todos os ministérios ficam com a mesma lista.
- **Tabela global de funções**, compartilhada: um ministério renomeando "Teclado" mudaria o de todos; e o nome único global obrigaria a nomes artificiais.
- **Texto livre no vínculo** (cada ministeriado digita a função): sem lista para filtrar e sem garantia de que "Violão" e "violao" são a mesma coisa.

## Consequências

- Cada ministério adapta a lista sem mudar o código. O custo é uma consulta a mais para validar os ids recebidos.
- As regras que dependem de "voz" usam o `tipo`, nunca o nome: um ministério pode chamar a função de "Canto" e continuar com vocalistas.
- Criar os padrões numa sessão de rota global exigiu gravar com o tenant do ministério novo dentro da mesma transação, o que levou ao `GravacaoNoMinisterio` (ADR 0002).

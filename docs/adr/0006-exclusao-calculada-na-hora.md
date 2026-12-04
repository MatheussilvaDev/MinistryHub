# ADR 0006 — Exclusão permitida calculada na hora (sem `can_delete`)

- **Status:** aceito
- **Data:** 03/12/2026 (decisão); registrado em 04/12/2026, na etapa 8
- **Etapa:** 4 em diante (função, ministeriado, repertório, escala)

## Contexto

Vários cadastros só podem ser excluídos se não estiverem em uso: função vinculada a ministeriado, ministeriado em escala, música ou momento em escala. Fora disso, o caminho é desativar, para manter o histórico. O frontend precisa saber de antemão se mostra o botão "excluir" ou "desativar".

Uma ideia do protótipo era uma coluna `can_delete`, atualizada quando o registro passasse a ser usado.

## Decisão

1. **Nada é gravado**: a possibilidade de excluir é calculada na hora, com consultas `exists` (ou uma consulta para a página inteira, na listagem).
2. Quem sabe se um registro está em uso é **o módulo que o usa**. Por isso a pergunta é uma **porta** (interface) no módulo dono do registro, implementada pelo módulo que o usa:

   | Porta (módulo dono) | Implementação (módulo que usa) |
   |---|---|
   | `FuncaoUsoVerificador` (`funcao`) | `FuncaoUsoVerificadorPorMinisteriado` (`ministeriado`) |
   | `VinculoEscalaVerificador` (`ministeriado`) | `VinculoEscalaVerificadorPorEscala` (`escala`) |
   | `MusicaUsoVerificador` (`repertorio`) | `MusicaUsoVerificadorPorEscala` (`escala`) |
   | `MomentoUsoVerificador` (`repertorio`) | `MomentoUsoVerificadorPorEscala` (`escala`) |

   Enquanto o módulo que usa não existia, uma implementação temporária respondia "não está em uso"; ela saiu quando a real chegou.
3. As respostas de ministeriado e música trazem **`podeExcluir`**. A exclusão de um registro em uso devolve 409 com uma mensagem que orienta a desativar.
4. **FKs `ON DELETE RESTRICT` como rede de segurança**: se a checagem falhar (corrida, ou um uso sem porta), o banco barra e o `GlobalExceptionHandler` transforma o SQLSTATE 23503 em 409 genérico ("O registro está vinculado a outros dados.").

## Alternativas consideradas

- **Coluna `can_delete`**: leitura barata, mas precisa ser atualizada a cada vínculo criado ou desfeito, em módulos diferentes, e fica errada na primeira vez que alguém esquecer.
- **Só a FK**, sem checagem prévia: funciona, mas a mensagem seria sempre a genérica, e o frontend não saberia antes de tentar.
- **Exclusão lógica** (marcar como excluído em vez de apagar): o "desativar" já cumpre esse papel para o que tem histórico; o que nunca foi usado pode sair de verdade.
- **O módulo dono consultar direto as tabelas dos outros**: inverteria a dependência (`funcao` conhecendo `ministeriado`, `repertorio` conhecendo `escala`).

## Consequências

- O valor está sempre certo, porque é lido na hora; o custo é uma consulta por detalhe e uma por página na listagem (`comEscala(ids)` recebe todos os ids de uma vez).
- As dependências entre módulos seguem num sentido só (`escala` → `repertorio` → `ministeriado` → `funcao`); o caminho de volta é sempre uma porta ou um evento (ADR 0001).
- Uma exceção conhecida: função usada só numa escala (o ministeriado perdeu a função depois) não tem porta própria e cai na FK, com o 409 genérico (ADR 0010).

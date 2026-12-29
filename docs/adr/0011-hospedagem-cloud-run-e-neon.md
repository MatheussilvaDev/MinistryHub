# ADR 0011 — Hospedagem no Cloud Run com Neon e senha de entrada

- **Status:** aceito, como teste; o plano é avaliar o Railway depois
- **Data:** 29/12/2026
- **Etapa:** publicação do MVP 1

## Contexto

O MVP 1 está pronto e vai ao ar antes do login, com o menor custo possível e um ministério usando. Sem login, a API não pode ficar aberta na internet.

## Decisão

1. **Cloud Run em São Paulo, um serviço com dois containers.** O nginx recebe as requisições e fala com o backend por localhost. O backend não tem endereço próprio, então não há como contornar a senha.
2. **Senha de entrada no nginx** (autenticação básica), ligada pela variável `SENHA_ACESSO`. Variável vazia impede o container de subir. Sai quando houver login.
3. **PostgreSQL no Neon**, plano grátis, em São Paulo, com conexão direta (o pooler em modo transação atrapalha o Flyway e o `pg_dump`).
4. **No máximo uma instância**, para limitar gasto e conexões. Sem uso, zero.
5. **Publicação pelo GitHub Actions** a cada merge na `main`, com identidade federada: nenhuma chave do Google guardada no GitHub. A conta que publica só mexe neste serviço e nas imagens dele.
6. **Backup próprio**, diário, num bucket privado, porque o Neon grátis só guarda 6 horas de histórico.

## Alternativas consideradas

- **Railway:** sempre ligado e mais simples, mas pago todo mês. É o próximo passo se a espera da primeira abertura incomodar.
- **Render grátis:** com 0,1 CPU, o backend não subiu em 150 segundos no nosso teste.
- **VM gratuita da Oracle:** a cota caiu pela metade em junho de 2026 sem aviso, e a manutenção do servidor seria nossa.
- **Dois serviços no Cloud Run:** o backend teria endereço público e precisaria de proteção própria.

## Consequências

- Depois de um tempo parado, a primeira abertura espera o Spring subir (9 a 20 segundos em testes locais com 2 e 1 CPU).
- A senha é uma só: quem a tem vê todos os ministérios, e não há registro de quem fez o quê.
- Só há configuração específica do Google em `deploy/cloud-run` e no job `publicar` do CI. As imagens rodam em qualquer lugar.

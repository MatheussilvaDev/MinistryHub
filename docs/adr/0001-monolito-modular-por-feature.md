# ADR 0001 — Monólito modular organizado por feature

- **Status:** aceito
- **Data:** 03/12/2026
- **Etapa:** 1 (base do projeto)

## Contexto

O MinistryHub vai cuidar de ministérios, funções, ministeriados, repertório e escalas, e mais tarde vai se integrar ao MinistryAudio. É mantido por uma pessoa, roda num único banco PostgreSQL e também serve de portfólio, então a estrutura precisa ser fácil de ler e de evoluir.

O protótipo estava organizado por camada técnica (`controller`, `service`, `repository`, `dto`, `mapper`, `model`). Nesse formato, uma mudança em "ministeriado" espalha arquivos por seis pacotes, e nada impede um módulo de usar a classe interna de outro.

## Decisão

Uma única aplicação Spring Boot (um deploy, um banco), com o código **agrupado por feature de domínio**:

```
com.mathdev.ministryhub
├── shared          (api, domain, infra: o que todos os módulos usam)
├── ministerio
├── funcao
├── ministeriado
├── repertorio
└── escala
```

Dentro de cada feature, os mesmos subpacotes:

| Subpacote | Conteúdo |
|---|---|
| `api` | Controllers e DTOs (records) de entrada e saída |
| `application` | Serviços que orquestram os casos de uso e as transações |
| `domain` | Entidades, regras de negócio, eventos e exceções do domínio |
| `infra` | Repositórios Spring Data e integrações |

Regras:

1. Um módulo só usa de outro o que é necessário (serviço de aplicação ou evento), nunca o repositório nem a entidade alheia diretamente pela `api`.
2. Quando um módulo não deve depender do outro, a conversa é por evento de domínio (ex.: `MinisterioCriado` cria as funções padrão na mesma transação).
3. `shared` não depende de nenhuma feature.

## Alternativas consideradas

- **Pacotes por camada técnica** (o protótipo): simples no começo, mas esconde o domínio e acopla tudo com tudo.
- **Microsserviços desde o início**: deploy, observabilidade e consistência entre serviços custariam muito mais que o benefício para um time de uma pessoa. O MinistryAudio fica separado por outro motivo (processamento pesado em Python), não por estilo.
- **Spring Modulith** para verificar as fronteiras: pode entrar depois; por enquanto a convenção e a revisão de PR bastam.

## Consequências

- Cada feature é lida e revisada num lugar só, e pode ser extraída para um serviço no futuro se precisar.
- As fronteiras entre módulos dependem de disciplina (e de revisão), não do compilador, até existir uma verificação automática.
- Classes muito usadas por todos (erros, auditoria, configuração web) vivem em `shared` e precisam ficar pequenas para não virar um "utils" genérico.

# Publicação

O sistema roda no **Google Cloud Run**, com o banco no **Neon**, os dois em São Paulo e dentro das cotas grátis. O porquê está no [ADR 0011](adr/0011-hospedagem-cloud-run-e-neon.md).

```mermaid
flowchart LR
    navegador -->|HTTPS e senha de entrada| web
    subgraph Cloud Run, um serviço só
        web["web: nginx com o Angular"] -->|/api por localhost| backend["backend: Spring Boot"]
    end
    backend --> neon[("Neon: PostgreSQL 17")]
    agenda["Todo dia, 3h"] --> dump["pg_dump"] --> bucket[("Bucket: 30 dias")]
    neon --> dump
```

Até existir login, uma **senha de entrada** única protege tudo. Quem a tem vê e edita qualquer ministério.

## Primeira vez

1. **Neon** (https://console.neon.tech): crie um projeto com **Postgres 17** na região **AWS South America (São Paulo)**. Em *Connect*, copie a connection string.
2. **Google Cloud** (https://console.cloud.google.com): crie um projeto e ative o faturamento nele. Anote o **id** do projeto (não é o nome).
3. Abra o [Cloud Shell](https://shell.cloud.google.com) e rode, com o id do seu projeto:

   ```bash
   git clone https://github.com/MatheussilvaDev/MinistryHub.git
   cd MinistryHub
   ./deploy/cloud-run/configurar.sh ID_DO_PROJETO
   ```

   Ele pede a connection string e a senha de entrada, que vão direto para o Secret Manager do seu projeto. No fim, mostra duas variáveis.
4. Cadastre `GCP_PROJETO` e `GCP_PROVEDOR` nos dois repositórios, em *Settings > Secrets and variables > Actions > Variables*.
5. Em *Actions > CI > Run workflow*, rode na `main` **primeiro o ministryhub-web** e, quando terminar, **o MinistryHub**. O endereço do sistema aparece no resumo da execução do MinistryHub.
6. Abra o endereço. O usuário é `ministryhub` e a senha é a que você escolheu.

Depois disso, cada merge na `main` de qualquer um dos dois publica sozinho, se o CI passar.

## No dia a dia

- **Primeira abertura lenta:** sem uso por um tempo, o Cloud Run desliga o sistema, e a abertura seguinte espera o Spring subir.
- **Trocar a senha de entrada ou o banco:** `./deploy/cloud-run/configurar.sh ID_DO_PROJETO --trocar-segredos` no Cloud Shell e, depois, rode o CI do MinistryHub de novo.
- **Voltar uma versão:** no console do Cloud Run, serviço `ministryhub`, aba *Revisions*, mande o tráfego para a revisão anterior. As imagens das 3 últimas versões ficam guardadas. As migrations não voltam.
- **Logs:** no console do Cloud Run, aba *Logs*.
- **Gasto:** o script cria um alerta por e-mail em 5 e em 20 na moeda da conta. Ele avisa, mas não desliga nada.

## Backup

Todo dia às 3h, um `pg_dump` vai para o bucket `ID_DO_PROJETO-backup` e fica 30 dias. O Neon grátis só volta 6 horas no tempo, então é este backup que vale.

Fazer um agora:

```bash
gcloud run jobs execute ministryhub-backup --region southamerica-east1 --project ID_DO_PROJETO --wait
gcloud storage ls gs://ID_DO_PROJETO-backup
```

Restaurar, sempre num banco **novo e vazio** (outro projeto no Neon), para não estragar o que existe:

```bash
gcloud storage cp gs://ID_DO_PROJETO-backup/ARQUIVO.dump .
docker run --rm -i postgres:17 pg_restore --no-owner -d 'CONNECTION_STRING_DO_BANCO_NOVO' < ARQUIVO.dump
```

Confira os dados e aponte o sistema para ele com `--trocar-segredos`.

## Mudar de hospedagem

Nada no código depende do Google. Em outro lugar (Railway, por exemplo) são as mesmas duas imagens, com estas variáveis:

| Container | Variáveis |
|---|---|
| web | `PORT`, `BACKEND_URL` (endereço interno do backend), `SENHA_ACESSO` |
| backend | `DB_URL` (JDBC), `DB_USER`, `DB_PASSWORD` |

Só o **web** pode ter endereço público: o backend não pede senha.

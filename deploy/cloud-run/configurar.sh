#!/usr/bin/env bash
# Prepara um projeto do Google Cloud para receber o MinistryHub. Rode no Cloud Shell:
#   ./deploy/cloud-run/configurar.sh <id-do-projeto>
# Pode rodar de novo sem medo: o que já existe é mantido.
# Para trocar a senha de entrada ou o banco:
#   ./deploy/cloud-run/configurar.sh <id-do-projeto> --trocar-segredos
set -euo pipefail

PROJETO=${1:?Uso: configurar.sh <id-do-projeto> [--trocar-segredos]}
TROCAR=${2:-}
REGIAO=southamerica-east1
# Ids dos repositórios MinistryHub e ministryhub-web no GitHub: só eles podem publicar.
REPOSITORIOS="['1482664484','1483838015']"
APP=ministryhub-app@$PROJETO.iam.gserviceaccount.com
PUBLICADOR=publicador@$PROJETO.iam.gserviceaccount.com
BACKUP=ministryhub-backup@$PROJETO.iam.gserviceaccount.com
BUCKET=$PROJETO-backup

export CLOUDSDK_CORE_PROJECT=$PROJETO CLOUDSDK_CORE_DISABLE_PROMPTS=1

titulo() { printf '\n== %s\n' "$1"; }
existe() { "$@" >/dev/null 2>&1; }

# Uma conta recém-criada demora alguns segundos para poder receber permissões.
tentar() {
  local i
  for i in 1 2 3 4 5; do
    "$@" >/dev/null && return
    echo "Tentando de novo em 10 segundos ($i de 5)..."
    sleep 10
  done
  echo "Não consegui executar: $*" >&2
  return 1
}

titulo "Conferindo o projeto"
NUMERO=$(gcloud projects describe "$PROJETO" --format='value(projectNumber)')
FATURAMENTO=$(gcloud billing projects describe "$PROJETO" --format='value(billingAccountName)')
if [ -z "$FATURAMENTO" ]; then
  echo "Ative o faturamento: https://console.cloud.google.com/billing/linkedaccount?project=$PROJETO" >&2
  exit 1
fi

titulo "Ligando os serviços (leva um ou dois minutos)"
gcloud services enable run.googleapis.com artifactregistry.googleapis.com \
  secretmanager.googleapis.com iam.googleapis.com iamcredentials.googleapis.com \
  sts.googleapis.com cloudscheduler.googleapis.com storage.googleapis.com \
  billingbudgets.googleapis.com cloudresourcemanager.googleapis.com

titulo "Segredos"
gravar_segredo() { # nome valor
  existe gcloud secrets describe "$1" ||
    gcloud secrets create "$1" --replication-policy=user-managed --locations="$REGIAO"
  local antigas versao
  antigas=$(gcloud secrets versions list "$1" --filter='state=ENABLED' --format='value(name)')
  printf '%s' "$2" | gcloud secrets versions add "$1" --data-file=-
  # As versões antigas não servem para mais nada e contam na cota grátis.
  for versao in $antigas; do
    gcloud secrets versions destroy "$versao" --secret="$1"
  done
}

falta_segredo() { ! existe gcloud secrets versions access latest --secret="$1"; }

if [ "$TROCAR" = --trocar-segredos ] || falta_segredo db-url || falta_segredo db-usuario || falta_segredo db-senha; then
  echo "Cole a connection string do Neon (postgresql://...). Ela não aparece na tela."
  read -rsp "Connection string: " CONEXAO; echo
  # O endereço "-pooler" do Neon não serve para o Flyway nem para o pg_dump; usamos o direto.
  mapfile -t BANCO < <(CONEXAO=$CONEXAO python3 - <<'PY'
import os
from urllib.parse import unquote, urlparse
u = urlparse(os.environ["CONEXAO"].strip().strip("'\""))
if u.scheme in ("postgresql", "postgres") and u.username and u.password and u.path.strip("/"):
    host = u.hostname.replace("-pooler.", ".", 1)
    print(f"jdbc:postgresql://{host}:{u.port or 5432}{u.path}?sslmode=require")
    print(unquote(u.username))
    print(unquote(u.password))
PY
  )
  if [ "${#BANCO[@]}" -ne 3 ]; then
    echo "Isso não parece uma connection string do Neon com usuário, senha e banco." >&2
    exit 1
  fi
  if command -v psql >/dev/null; then
    VERSAO=$(PGUSER=${BANCO[1]} PGPASSWORD=${BANCO[2]} psql -XAt "${BANCO[0]#jdbc:}" -c 'show server_version_num')
    if [ "${VERSAO:0:2}" != 17 ]; then
      echo "O banco precisa ser PostgreSQL 17 (este é ${VERSAO:0:2}). Crie outro projeto no Neon com a versão 17." >&2
      exit 1
    fi
  fi
  gravar_segredo db-url "${BANCO[0]}"
  gravar_segredo db-usuario "${BANCO[1]}"
  gravar_segredo db-senha "${BANCO[2]}"
fi

if [ "$TROCAR" = --trocar-segredos ] || falta_segredo senha-acesso; then
  echo "Escolha a senha de entrada do sistema: pelo menos 12 caracteres, sem acentos."
  while true; do
    read -rsp "Senha de entrada: " SENHA; echo
    read -rsp "De novo: " SENHA2; echo
    if [ "$SENHA" != "$SENHA2" ]; then echo "As duas não são iguais."
    elif [ "${#SENHA}" -lt 12 ] || LC_ALL=C grep -q '[^ -~]' <<<"$SENHA"; then echo "Use pelo menos 12 caracteres, sem acentos."
    else break; fi
  done
  gravar_segredo senha-acesso "$SENHA"
fi

titulo "Contas de serviço e permissões"
conta() { # nome descrição
  existe gcloud iam service-accounts describe "$1@$PROJETO.iam.gserviceaccount.com" ||
    gcloud iam service-accounts create "$1" --display-name="$2"
}
conta ministryhub-app "MinistryHub: o sistema"
conta ministryhub-backup "MinistryHub: backup diário"
conta publicador "MinistryHub: publicação pelo GitHub"

ler_segredo() { # segredo conta
  tentar gcloud secrets add-iam-policy-binding "$1" \
    --member="serviceAccount:$2" --role=roles/secretmanager.secretAccessor
}
for segredo in db-url db-usuario db-senha; do
  ler_segredo "$segredo" "$APP"
  ler_segredo "$segredo" "$BACKUP"
done
ler_segredo senha-acesso "$APP"

titulo "Repositório de imagens"
existe gcloud artifacts repositories describe ministryhub --location="$REGIAO" ||
  gcloud artifacts repositories create ministryhub --location="$REGIAO" --repository-format=docker
POLITICA=$(mktemp)
cat > "$POLITICA" <<'JSON'
[
  {"name": "apagar-antigas", "action": {"type": "Delete"}, "condition": {"olderThan": "1d"}},
  {"name": "manter-3", "action": {"type": "Keep"}, "mostRecentVersions": {"keepCount": 3}}
]
JSON
gcloud artifacts repositories set-cleanup-policies ministryhub --location="$REGIAO" --policy="$POLITICA" --no-dry-run >/dev/null
tentar gcloud artifacts repositories add-iam-policy-binding ministryhub --location="$REGIAO" \
  --member="serviceAccount:$PUBLICADOR" --role=roles/artifactregistry.writer

titulo "Serviço no Cloud Run"
# Começa com a página de exemplo do Google; a primeira publicação põe o sistema no lugar.
# O acesso é liberado aqui para o CI não precisar de permissão para mudar quem acessa.
# Quem protege o sistema é a senha de entrada do nginx.
existe gcloud run services describe ministryhub --region="$REGIAO" ||
  tentar gcloud run deploy ministryhub --region="$REGIAO" --service-account="$APP" \
    --image=us-docker.pkg.dev/cloudrun/container/hello --max-instances=1 --allow-unauthenticated
tentar gcloud run services add-iam-policy-binding ministryhub --region="$REGIAO" \
  --member="serviceAccount:$PUBLICADOR" --role=roles/run.developer
tentar gcloud iam service-accounts add-iam-policy-binding "$APP" \
  --member="serviceAccount:$PUBLICADOR" --role=roles/iam.serviceAccountUser

titulo "Publicação pelo GitHub, sem chave guardada"
existe gcloud iam workload-identity-pools describe github --location=global ||
  gcloud iam workload-identity-pools create github --location=global --display-name=GitHub
existe gcloud iam workload-identity-pools providers describe github --location=global --workload-identity-pool=github ||
  gcloud iam workload-identity-pools providers create-oidc github --location=global \
    --workload-identity-pool=github --issuer-uri=https://token.actions.githubusercontent.com \
    --attribute-mapping=google.subject=assertion.sub \
    --attribute-condition="assertion.repository_id in $REPOSITORIOS && assertion.ref == 'refs/heads/main'"
POOL=projects/$NUMERO/locations/global/workloadIdentityPools/github
tentar gcloud iam service-accounts add-iam-policy-binding "$PUBLICADOR" \
  --member="principalSet://iam.googleapis.com/$POOL/*" --role=roles/iam.workloadIdentityUser

titulo "Backup diário (3h, guardado por 30 dias)"
existe gcloud storage buckets describe "gs://$BUCKET" ||
  gcloud storage buckets create "gs://$BUCKET" --location="$REGIAO" \
    --uniform-bucket-level-access --public-access-prevention
VALIDADE=$(mktemp)
echo '{"rule": [{"action": {"type": "Delete"}, "condition": {"age": 30}}]}' > "$VALIDADE"
gcloud storage buckets update "gs://$BUCKET" --lifecycle-file="$VALIDADE" >/dev/null
tentar gcloud storage buckets add-iam-policy-binding "gs://$BUCKET" \
  --member="serviceAccount:$BACKUP" --role=roles/storage.objectUser
# Grava em /tmp e copia depois: o pg_dump volta no arquivo para completar o índice, e o bucket
# montado como pasta não lida bem com isso. (Sem vírgulas: o gcloud separa os argumentos por elas.)
# shellcheck disable=SC2016
COMANDO='set -e; pg_dump --format=custom --no-owner --file=/tmp/b "${DB_URL#jdbc:}"; cp /tmp/b /backup/ministryhub-$(date +%Y-%m-%d-%H%M).dump'
tentar gcloud run jobs deploy ministryhub-backup --region="$REGIAO" --service-account="$BACKUP" \
  --image=docker.io/library/postgres:17 --command=bash --args=-c,"$COMANDO" \
  --set-secrets=DB_URL=db-url:latest,PGUSER=db-usuario:latest,PGPASSWORD=db-senha:latest \
  --add-volume="name=backup,type=cloud-storage,bucket=$BUCKET" \
  --add-volume-mount=volume=backup,mount-path=/backup --max-retries=2 --task-timeout=10m
tentar gcloud run jobs add-iam-policy-binding ministryhub-backup --region="$REGIAO" \
  --member="serviceAccount:$BACKUP" --role=roles/run.invoker
existe gcloud scheduler jobs describe ministryhub-backup --location="$REGIAO" ||
  tentar gcloud scheduler jobs create http ministryhub-backup --location="$REGIAO" \
    --schedule='0 3 * * *' --time-zone=America/Sao_Paulo --http-method=POST \
    --uri="https://run.googleapis.com/v2/projects/$PROJETO/locations/$REGIAO/jobs/ministryhub-backup:run" \
    --oauth-service-account-email="$BACKUP"

titulo "Alerta de gasto"
# Avisa por e-mail; não desliga nada. O valor é na moeda da conta de faturamento.
CONTA=${FATURAMENTO#billingAccounts/}
if ! ORCAMENTOS=$(gcloud billing budgets list --billing-account="$CONTA" --format='value(displayName)' 2>/dev/null) ||
  { ! grep -qx MinistryHub <<<"$ORCAMENTOS" &&
    ! gcloud billing budgets create --billing-account="$CONTA" --display-name=MinistryHub \
      --budget-amount=20 --filter-projects="projects/$PROJETO" \
      --threshold-rule=percent=0.25 --threshold-rule=percent=1.0 >/dev/null; }; then
  echo "Não consegui criar o alerta. Crie à mão: https://console.cloud.google.com/billing/$CONTA/budgets"
fi

titulo "Pronto"
cat <<FIM
Cadastre estas duas variáveis nos DOIS repositórios do GitHub:

  GCP_PROJETO   $PROJETO
  GCP_PROVEDOR  $POOL/providers/github

  https://github.com/MatheussilvaDev/MinistryHub/settings/variables/actions
  https://github.com/MatheussilvaDev/ministryhub-web/settings/variables/actions
FIM

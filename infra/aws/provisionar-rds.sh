#!/usr/bin/env bash
set -euo pipefail

STAGE="${1:-dev}"
REGION="${AWS_REGION:-us-east-1}"
INSTANCIA="siniestrofacil-denuncias-${STAGE}"
SG_NOMBRE="siniestrofacil-rds-${STAGE}"
DB_NAME="db_denuncias"
DB_USER="${DB_USERNAME:-admin}"

salida() {
  if [ -n "${GITHUB_OUTPUT:-}" ]; then echo "$1=$2" >> "$GITHUB_OUTPUT"; fi
}

if [ -z "${DB_PASSWORD:-}" ]; then
  echo ">> DB_PASSWORD no definida: se omite RDS y la Lambda usa H2 en memoria."
  salida modo h2
  if [ -n "${GITHUB_STEP_SUMMARY:-}" ]; then
    echo "### Base de datos: H2 en memoria (sin el secret DENUNCIAS_DB_PASSWORD)" >> "$GITHUB_STEP_SUMMARY"
  fi
  exit 0
fi

echo ">> Region: ${REGION} | Stage: ${STAGE} | Instancia: ${INSTANCIA}"

VPC_ID=$(aws ec2 describe-vpcs --region "$REGION" --filters Name=isDefault,Values=true \
  --query 'Vpcs[0].VpcId' --output text)
SG_ID=$(aws ec2 describe-security-groups --region "$REGION" \
  --filters Name=group-name,Values="$SG_NOMBRE" Name=vpc-id,Values="$VPC_ID" \
  --query 'SecurityGroups[0].GroupId' --output text)
if [ "$SG_ID" = "None" ] || [ -z "$SG_ID" ]; then
  echo ">> Creando security group ${SG_NOMBRE}"
  SG_ID=$(aws ec2 create-security-group --region "$REGION" --vpc-id "$VPC_ID" \
    --group-name "$SG_NOMBRE" --description "MySQL de SiniestroFacil (${STAGE})" \
    --query GroupId --output text)
  aws ec2 authorize-security-group-ingress --region "$REGION" --group-id "$SG_ID" \
    --protocol tcp --port 3306 --cidr 0.0.0.0/0
fi
echo ">> Security group: ${SG_ID}"

ESTADO=$(aws rds describe-db-instances --region "$REGION" --db-instance-identifier "$INSTANCIA" \
  --query 'DBInstances[0].DBInstanceStatus' --output text 2>/dev/null || echo "no-existe")
echo ">> Estado actual: ${ESTADO}"

case "$ESTADO" in
  no-existe)
    echo ">> Creando la instancia"
    aws rds create-db-instance --region "$REGION" \
      --db-instance-identifier "$INSTANCIA" \
      --engine mysql \
      --db-instance-class db.t3.micro \
      --allocated-storage 20 \
      --storage-type gp2 \
      --master-username "$DB_USER" \
      --master-user-password "$DB_PASSWORD" \
      --db-name "$DB_NAME" \
      --vpc-security-group-ids "$SG_ID" \
      --publicly-accessible \
      --no-multi-az \
      --backup-retention-period 0 \
      --tags Key=Proyecto,Value=SiniestroFacil Key=Stage,Value="$STAGE" >/dev/null
    ;;
  stopped)
    echo ">> La instancia estaba detenida: iniciandola"
    aws rds start-db-instance --region "$REGION" --db-instance-identifier "$INSTANCIA" >/dev/null
    ;;
  stopping)
    aws rds wait db-instance-stopped --region "$REGION" --db-instance-identifier "$INSTANCIA" || true
    aws rds start-db-instance --region "$REGION" --db-instance-identifier "$INSTANCIA" >/dev/null
    ;;
esac

echo ">> Esperando a que la instancia quede disponible"
aws rds wait db-instance-available --region "$REGION" --db-instance-identifier "$INSTANCIA"

ENDPOINT=$(aws rds describe-db-instances --region "$REGION" --db-instance-identifier "$INSTANCIA" \
  --query 'DBInstances[0].Endpoint.Address' --output text)
DB_URL="jdbc:mysql://${ENDPOINT}:3306/${DB_NAME}?createDatabaseIfNotExist=true&serverTimezone=America/Santiago&sslMode=REQUIRED"

echo ">> RDS listo: ${ENDPOINT}"
salida modo rds
salida db_url "$DB_URL"
salida db_username "$DB_USER"

if [ -n "${GITHUB_STEP_SUMMARY:-}" ]; then
  {
    echo "### Base de datos provisionada (Amazon RDS MySQL)"
    echo "| Recurso | Valor |"
    echo "|---|---|"
    echo "| Instancia | \`${INSTANCIA}\` (db.t3.micro) |"
    echo "| Endpoint | \`${ENDPOINT}\` |"
    echo "| Security group | \`${SG_ID}\` |"
  } >> "$GITHUB_STEP_SUMMARY"
fi

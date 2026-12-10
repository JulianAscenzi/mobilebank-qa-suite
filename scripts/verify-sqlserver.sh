#!/usr/bin/env bash
set -euo pipefail

mkdir -p evidence/sql

docker exec mobilebank-sqlserver /opt/mssql-tools18/bin/sqlcmd \
  -S localhost -U sa -P 'MobileBank_Qa2026!' -C \
  -i /docker-entrypoint-initdb.d/04_qa_validation_queries.sql \
  > evidence/sql/sql-verification-report.txt

cat evidence/sql/sql-verification-report.txt

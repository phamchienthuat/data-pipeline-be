#!/bin/sh
# Chạy một lần khi volume Postgres được khởi tạo lần đầu: tạo DB riêng cho Airflow và Hive Metastore.
set -e

for db in "${AIRFLOW_DB:-airflow_db}" "${METASTORE_DB:-metastore_db}"; do
  psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname postgres <<-SQL
	CREATE DATABASE "$db" OWNER "$POSTGRES_USER";
SQL
done

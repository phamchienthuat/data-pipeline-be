-- Job test Hudi: ghi 20 dòng giả vào bảng Hudi (COPY_ON_WRITE) trên MinIO, rồi đọc lại.
SET 'execution.runtime-mode' = 'batch';
SET 'sql-client.execution.result-mode' = 'tableau';

CREATE TEMPORARY TABLE source_events (
    id BIGINT,
    name STRING,
    amount INT
) WITH (
    'connector' = 'datagen',
    'number-of-rows' = '20',
    'fields.id.kind' = 'sequence',
    'fields.id.start' = '1',
    'fields.id.end' = '20',
    'fields.name.length' = '8',
    'fields.amount.min' = '1',
    'fields.amount.max' = '100'
);

CREATE TABLE customers_hudi (
    id BIGINT,
    name STRING,
    amount INT,
    PRIMARY KEY (id) NOT ENFORCED
) WITH (
    'connector' = 'hudi',
    'path' = 's3a://lakehouse/hudi/customers_hudi',
    'table.type' = 'COPY_ON_WRITE',
    'write.tasks' = '1',
    -- S3/MinIO không hỗ trợ tạo file nguyên tử nên không dùng FileSystemBasedLockProvider; 1 writer duy nhất nên lock trong process là đủ
    'hoodie.write.lock.provider' = 'org.apache.hudi.client.transaction.lock.InProcessLockProvider',
    -- đăng ký bảng vào Hive Metastore để Trino đọc được
    'hive_sync.enabled' = 'true',
    'hive_sync.mode' = 'hms',
    'hive_sync.metastore.uris' = 'thrift://hive-metastore:9083',
    'hive_sync.db' = 'default',
    'hive_sync.table' = 'customers_hudi'
);

INSERT INTO customers_hudi SELECT id, name, amount FROM source_events;

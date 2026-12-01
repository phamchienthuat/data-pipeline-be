-- Job test: sinh 20 dòng giả, cộng dồn theo nhóm, in ra stdout của TaskManager.
SET 'execution.runtime-mode' = 'streaming';
SET 'sql-client.execution.result-mode' = 'tableau';

CREATE TEMPORARY TABLE source_events (
    id BIGINT,
    category AS CAST(MOD(id, 3) AS STRING),
    amount INT
) WITH (
    'connector' = 'datagen',
    'number-of-rows' = '20',
    'rows-per-second' = '10',
    'fields.id.kind' = 'sequence',
    'fields.id.start' = '1',
    'fields.id.end' = '20',
    'fields.amount.min' = '1',
    'fields.amount.max' = '100'
);

CREATE TEMPORARY TABLE sink_print (
    category STRING,
    total_amount BIGINT,
    cnt BIGINT,
    PRIMARY KEY (category) NOT ENFORCED
) WITH (
    'connector' = 'print'
);

INSERT INTO sink_print
SELECT category, SUM(amount), COUNT(*)
FROM source_events
GROUP BY category;

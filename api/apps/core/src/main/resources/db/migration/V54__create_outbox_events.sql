-- Outbox transacional para publicação atômica no RabbitMQ e sincronização cross-DB (DT-69).
-- Dependência funcional única em BCNF: id -> demais atributos; payload é jsonb opaco de transporte.
CREATE TABLE outbox_events (
    id              uuid PRIMARY KEY,
    destination     varchar(30)  NOT NULL DEFAULT 'RABBITMQ',
    routing_key     varchar(120) NOT NULL,
    payload_type    varchar(180) NOT NULL,
    payload         jsonb        NOT NULL,
    status          varchar(20)  NOT NULL DEFAULT 'PENDING',
    attempts        integer      NOT NULL DEFAULT 0,
    next_attempt_at timestamp with time zone NOT NULL,
    locked_until    timestamp with time zone,
    created_at      timestamp with time zone NOT NULL DEFAULT now(),
    published_at    timestamp with time zone,
    last_error      varchar(500),
    CONSTRAINT chk_outbox_events_destination CHECK (destination IN ('RABBITMQ', 'CROSS_DB')),
    CONSTRAINT chk_outbox_events_status CHECK (status IN ('PENDING', 'PUBLISHED', 'FAILED')),
    CONSTRAINT chk_outbox_events_attempts CHECK (attempts >= 0)
);

-- Busca paginada de eventos pendentes vencidos pelo relay com FOR UPDATE SKIP LOCKED.
CREATE INDEX idx_outbox_events_pending_due
    ON outbox_events (next_attempt_at, id)
    WHERE status = 'PENDING';

-- Retenção e expurgo periódico de eventos já entregues.
CREATE INDEX idx_outbox_events_published_cleanup
    ON outbox_events (published_at)
    WHERE status = 'PUBLISHED';

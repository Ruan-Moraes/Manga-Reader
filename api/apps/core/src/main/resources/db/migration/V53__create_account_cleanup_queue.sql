CREATE TABLE account_cleanup_queue (
    user_id uuid PRIMARY KEY REFERENCES users (id) ON DELETE CASCADE,
    next_attempt_at timestamp with time zone NOT NULL
);

-- Busca paginada das próximas limpezas, incluindo reprocessamentos.
CREATE INDEX idx_account_cleanup_queue_due ON account_cleanup_queue (next_attempt_at, user_id);

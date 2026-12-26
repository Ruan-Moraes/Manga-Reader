-- Projeção mínima BCNF (title_id -> adult) para paginação SQL de user_libraries no modo HIDE (DT-72).
-- Evita carregar toda a biblioteca em memória ou duplicar o catálogo no PostgreSQL.
CREATE TABLE title_visibility_flags (
    title_id   varchar(64) PRIMARY KEY,
    adult      boolean     NOT NULL DEFAULT false,
    updated_at timestamp with time zone NOT NULL DEFAULT now()
);

-- Cobre paginação ordenada da biblioteca por usuário (geral e filtrada por lista).
CREATE INDEX idx_user_libraries_user_saved_at
    ON user_libraries (user_id, saved_at DESC, id);

CREATE INDEX idx_user_libraries_user_list_saved_at
    ON user_libraries (user_id, list, saved_at DESC, id);

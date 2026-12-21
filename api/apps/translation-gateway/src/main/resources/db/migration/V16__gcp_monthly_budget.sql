CREATE TABLE gcp_monthly_budget (
    month_start date NOT NULL CHECK (EXTRACT(DAY FROM month_start) = 1),
    currency char(3) NOT NULL CHECK (currency = 'BRL'),
    reserved_cents bigint NOT NULL CHECK (reserved_cents BETWEEN 0 AND 10000),
    excess_cents bigint NOT NULL DEFAULT 0 CHECK (excess_cents >= 0),
    CHECK (excess_cents = 0 OR reserved_cents = 10000),
    PRIMARY KEY (month_start, currency)
);

ALTER TABLE volatile_processing_attempts
    DROP CONSTRAINT volatile_processing_attempts_error_code_check,
    ADD CONSTRAINT volatile_processing_attempts_error_code_check CHECK (error_code IS NULL OR error_code IN (
        'internal-error', 'ocr-unavailable', 'ocr-invalid-response', 'quota-exceeded',
        'translation-unavailable', 'translation-invalid-request', 'translation-invalid-response'
    ));

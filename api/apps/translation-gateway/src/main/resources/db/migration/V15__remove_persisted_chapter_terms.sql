-- The volatile gateway keeps chapter terms in process memory.
-- Existing glossary rows are retired along with the table; the mobile copy can reseed the gateway.
DROP TABLE translation_context_terms;

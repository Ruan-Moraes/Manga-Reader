import { advanceAppSchemaVersion, type AppDatabase } from '@/shared/storage';

const CURRENT_SCHEMA_VERSION = 6;

const LANGUAGE_CHECK = "'ja', 'en', 'es', 'ko', 'zh-Hans', 'zh-Hant', 'pt-BR'";

const CREATE_SCHEMA = `
PRAGMA foreign_keys = ON;
PRAGMA journal_mode = WAL;
CREATE TABLE IF NOT EXISTS local_media_import_drafts (
    id TEXT PRIMARY KEY NOT NULL,
    slot TEXT NOT NULL UNIQUE CHECK (slot = 'active'),
    created_at INTEGER NOT NULL,
    updated_at INTEGER NOT NULL,
    confirmed_at INTEGER,
    source_language TEXT NOT NULL DEFAULT 'ja' CHECK (source_language IN (${LANGUAGE_CHECK})),
    target_language TEXT NOT NULL DEFAULT 'pt-BR' CHECK (target_language IN (${LANGUAGE_CHECK})),
    languages_confirmed_at INTEGER,
    CONSTRAINT chk_local_media_import_drafts_language_pair CHECK (source_language <> target_language)
);
CREATE TABLE IF NOT EXISTS local_media_import_items (
    id TEXT PRIMARY KEY NOT NULL,
    draft_id TEXT NOT NULL,
    position INTEGER NOT NULL CHECK (position >= 0),
    local_filename TEXT NOT NULL UNIQUE,
    byte_size INTEGER NOT NULL CHECK (byte_size >= 0),
    mime_hint TEXT,
    created_at INTEGER NOT NULL,
    media_validation_status TEXT NOT NULL DEFAULT 'PENDING' CHECK (media_validation_status IN ('PENDING', 'VALID', 'INVALID')),
    media_validation_error TEXT CHECK (media_validation_error IN ('MISSING_FILE', 'EMPTY_FILE', 'FILE_CHANGED', 'UNSUPPORTED_FORMAT', 'CORRUPTED', 'DIMENSIONS_UNSAFE')),
    detected_mime_type TEXT CHECK (detected_mime_type IN ('image/jpeg', 'image/png', 'image/webp')),
    width_px INTEGER CHECK (width_px > 0),
    height_px INTEGER CHECK (height_px > 0),
    validated_at INTEGER CHECK (validated_at > 0),
    validation_policy_version INTEGER CHECK (validation_policy_version > 0),
    CONSTRAINT fk_local_media_import_items_draft
        FOREIGN KEY (draft_id) REFERENCES local_media_import_drafts(id) ON DELETE CASCADE,
    CONSTRAINT uk_local_media_import_items_position UNIQUE (draft_id, position),
    CONSTRAINT chk_local_media_import_items_validation CHECK (
        (media_validation_status = 'PENDING' AND media_validation_error IS NULL AND detected_mime_type IS NULL AND width_px IS NULL AND height_px IS NULL AND validated_at IS NULL AND validation_policy_version IS NULL)
        OR (media_validation_status = 'VALID' AND media_validation_error IS NULL AND detected_mime_type IS NOT NULL AND width_px IS NOT NULL AND height_px IS NOT NULL AND validated_at IS NOT NULL AND validation_policy_version IS NOT NULL)
        OR (media_validation_status = 'INVALID' AND media_validation_error IS NOT NULL AND validated_at IS NOT NULL AND validation_policy_version IS NOT NULL)
    )
);
`;

interface TableColumnRow {
    name: string;
}

interface TableSqlRow {
    sql: string | null;
}

export async function migrateLocalMediaImportSchema(database: AppDatabase): Promise<void> {
    await database.execAsync(CREATE_SCHEMA);

    let columns = await database.getAllAsync<TableColumnRow>('PRAGMA table_info(local_media_import_drafts)', []);

    if (!columns.some(column => column.name === 'confirmed_at')) {
        await database.execAsync('ALTER TABLE local_media_import_drafts ADD COLUMN confirmed_at INTEGER;');

        columns = await database.getAllAsync<TableColumnRow>('PRAGMA table_info(local_media_import_drafts)', []);
    }

    if (!columns.some(column => column.name === 'source_language')) {
        await database.execAsync('PRAGMA foreign_keys = OFF;');

        try {
            await database.execAsync(`
BEGIN IMMEDIATE;
DROP TABLE IF EXISTS local_media_import_items_v3;
DROP TABLE IF EXISTS local_media_import_drafts_v3;
CREATE TABLE local_media_import_drafts_v3 (
    id TEXT PRIMARY KEY NOT NULL,
    slot TEXT NOT NULL UNIQUE CHECK (slot = 'active'),
    created_at INTEGER NOT NULL,
    updated_at INTEGER NOT NULL,
    confirmed_at INTEGER,
    source_language TEXT NOT NULL DEFAULT 'ja' CHECK (source_language IN ('ja', 'en', 'es', 'ko', 'zh', 'pt-BR')),
    target_language TEXT NOT NULL DEFAULT 'pt-BR' CHECK (target_language IN ('ja', 'en', 'es', 'ko', 'zh', 'pt-BR')),
    languages_confirmed_at INTEGER,
    CONSTRAINT chk_local_media_import_drafts_language_pair CHECK (source_language <> target_language)
);
CREATE TABLE local_media_import_items_v3 (
    id TEXT PRIMARY KEY NOT NULL,
    draft_id TEXT NOT NULL,
    position INTEGER NOT NULL CHECK (position >= 0),
    local_filename TEXT NOT NULL UNIQUE,
    byte_size INTEGER NOT NULL CHECK (byte_size >= 0),
    mime_hint TEXT,
    created_at INTEGER NOT NULL,
    CONSTRAINT fk_local_media_import_items_draft
        FOREIGN KEY (draft_id) REFERENCES local_media_import_drafts_v3(id) ON DELETE CASCADE,
    CONSTRAINT uk_local_media_import_items_position UNIQUE (draft_id, position)
);
INSERT INTO local_media_import_drafts_v3
    (id, slot, created_at, updated_at, confirmed_at, source_language, target_language, languages_confirmed_at)
SELECT id, slot, created_at, updated_at, confirmed_at, 'ja', 'pt-BR', NULL
FROM local_media_import_drafts;
INSERT INTO local_media_import_items_v3
    (id, draft_id, position, local_filename, byte_size, mime_hint, created_at)
SELECT id, draft_id, position, local_filename, byte_size, mime_hint, created_at
FROM local_media_import_items;
DROP TABLE local_media_import_items;
DROP TABLE local_media_import_drafts;
ALTER TABLE local_media_import_drafts_v3 RENAME TO local_media_import_drafts;
ALTER TABLE local_media_import_items_v3 RENAME TO local_media_import_items;
COMMIT;
`);
            const violations = await database.getAllAsync<unknown>('PRAGMA foreign_key_check', []);

            if (violations.length > 0) throw new Error('localMediaImport.foreignKeyViolation');
        } catch (error) {
            await database.execAsync('ROLLBACK;').catch(() => undefined);

            throw error;
        } finally {
            await database.execAsync('PRAGMA foreign_keys = ON;');
        }
    }

    const itemColumns = await database.getAllAsync<TableColumnRow>('PRAGMA table_info(local_media_import_items)', []);

    if (!itemColumns.some(column => column.name === 'media_validation_status')) {
        await database.execAsync('PRAGMA foreign_keys = OFF;');

        try {
            await database.execAsync(`
BEGIN IMMEDIATE;
DROP TABLE IF EXISTS local_media_import_items_v4;
CREATE TABLE local_media_import_items_v4 (
    id TEXT PRIMARY KEY NOT NULL,
    draft_id TEXT NOT NULL,
    position INTEGER NOT NULL CHECK (position >= 0),
    local_filename TEXT NOT NULL UNIQUE,
    byte_size INTEGER NOT NULL CHECK (byte_size >= 0),
    mime_hint TEXT,
    created_at INTEGER NOT NULL,
    media_validation_status TEXT NOT NULL DEFAULT 'PENDING' CHECK (media_validation_status IN ('PENDING', 'VALID', 'INVALID')),
    media_validation_error TEXT CHECK (media_validation_error IN ('MISSING_FILE', 'EMPTY_FILE', 'FILE_CHANGED', 'UNSUPPORTED_FORMAT', 'CORRUPTED', 'DIMENSIONS_UNSAFE')),
    detected_mime_type TEXT CHECK (detected_mime_type IN ('image/jpeg', 'image/png', 'image/webp')),
    width_px INTEGER CHECK (width_px > 0),
    height_px INTEGER CHECK (height_px > 0),
    validated_at INTEGER CHECK (validated_at > 0),
    validation_policy_version INTEGER CHECK (validation_policy_version > 0),
    CONSTRAINT fk_local_media_import_items_draft
        FOREIGN KEY (draft_id) REFERENCES local_media_import_drafts(id) ON DELETE CASCADE,
    CONSTRAINT uk_local_media_import_items_position UNIQUE (draft_id, position),
    CONSTRAINT chk_local_media_import_items_validation CHECK (
        (media_validation_status = 'PENDING' AND media_validation_error IS NULL AND detected_mime_type IS NULL AND width_px IS NULL AND height_px IS NULL AND validated_at IS NULL AND validation_policy_version IS NULL)
        OR (media_validation_status = 'VALID' AND media_validation_error IS NULL AND detected_mime_type IS NOT NULL AND width_px IS NOT NULL AND height_px IS NOT NULL AND validated_at IS NOT NULL AND validation_policy_version IS NOT NULL)
        OR (media_validation_status = 'INVALID' AND media_validation_error IS NOT NULL AND validated_at IS NOT NULL AND validation_policy_version IS NOT NULL)
    )
);
INSERT INTO local_media_import_items_v4
    (id, draft_id, position, local_filename, byte_size, mime_hint, created_at)
SELECT id, draft_id, position, local_filename, byte_size, mime_hint, created_at
FROM local_media_import_items;
DROP TABLE local_media_import_items;
ALTER TABLE local_media_import_items_v4 RENAME TO local_media_import_items;
COMMIT;
`);
            const violations = await database.getAllAsync<unknown>('PRAGMA foreign_key_check', []);

            if (violations.length > 0) throw new Error('localMediaImport.foreignKeyViolation');
        } catch (error) {
            await database.execAsync('ROLLBACK;').catch(() => undefined);

            throw error;
        } finally {
            await database.execAsync('PRAGMA foreign_keys = ON;');
        }
    }

    const draftSchema = await database.getFirstAsync<TableSqlRow>(
        "SELECT sql FROM sqlite_master WHERE type = 'table' AND name = 'local_media_import_drafts' LIMIT 1",
        [],
    );

    if (!draftSchema?.sql?.includes("'zh-Hans'")) {
        await database.execAsync('PRAGMA foreign_keys = OFF;');

        try {
            await database.execAsync(`
BEGIN IMMEDIATE;
DROP TABLE IF EXISTS local_media_import_items_v6;
DROP TABLE IF EXISTS local_media_import_drafts_v6;
CREATE TABLE local_media_import_drafts_v6 (
    id TEXT PRIMARY KEY NOT NULL,
    slot TEXT NOT NULL UNIQUE CHECK (slot = 'active'),
    created_at INTEGER NOT NULL,
    updated_at INTEGER NOT NULL,
    confirmed_at INTEGER,
    source_language TEXT NOT NULL DEFAULT 'ja' CHECK (source_language IN (${LANGUAGE_CHECK})),
    target_language TEXT NOT NULL DEFAULT 'pt-BR' CHECK (target_language IN (${LANGUAGE_CHECK})),
    languages_confirmed_at INTEGER,
    CONSTRAINT chk_local_media_import_drafts_language_pair CHECK (source_language <> target_language)
);
CREATE TABLE local_media_import_items_v6 (
    id TEXT PRIMARY KEY NOT NULL,
    draft_id TEXT NOT NULL,
    position INTEGER NOT NULL CHECK (position >= 0),
    local_filename TEXT NOT NULL UNIQUE,
    byte_size INTEGER NOT NULL CHECK (byte_size >= 0),
    mime_hint TEXT,
    created_at INTEGER NOT NULL,
    media_validation_status TEXT NOT NULL DEFAULT 'PENDING' CHECK (media_validation_status IN ('PENDING', 'VALID', 'INVALID')),
    media_validation_error TEXT CHECK (media_validation_error IN ('MISSING_FILE', 'EMPTY_FILE', 'FILE_CHANGED', 'UNSUPPORTED_FORMAT', 'CORRUPTED', 'DIMENSIONS_UNSAFE')),
    detected_mime_type TEXT CHECK (detected_mime_type IN ('image/jpeg', 'image/png', 'image/webp')),
    width_px INTEGER CHECK (width_px > 0),
    height_px INTEGER CHECK (height_px > 0),
    validated_at INTEGER CHECK (validated_at > 0),
    validation_policy_version INTEGER CHECK (validation_policy_version > 0),
    CONSTRAINT fk_local_media_import_items_draft
        FOREIGN KEY (draft_id) REFERENCES local_media_import_drafts_v6(id) ON DELETE CASCADE,
    CONSTRAINT uk_local_media_import_items_position UNIQUE (draft_id, position),
    CONSTRAINT chk_local_media_import_items_validation CHECK (
        (media_validation_status = 'PENDING' AND media_validation_error IS NULL AND detected_mime_type IS NULL AND width_px IS NULL AND height_px IS NULL AND validated_at IS NULL AND validation_policy_version IS NULL)
        OR (media_validation_status = 'VALID' AND media_validation_error IS NULL AND detected_mime_type IS NOT NULL AND width_px IS NOT NULL AND height_px IS NOT NULL AND validated_at IS NOT NULL AND validation_policy_version IS NOT NULL)
        OR (media_validation_status = 'INVALID' AND media_validation_error IS NOT NULL AND validated_at IS NOT NULL AND validation_policy_version IS NOT NULL)
    )
);
INSERT INTO local_media_import_drafts_v6
    (id, slot, created_at, updated_at, confirmed_at, source_language, target_language, languages_confirmed_at)
SELECT id, slot, created_at, updated_at, confirmed_at,
       CASE source_language WHEN 'zh' THEN 'zh-Hans' ELSE source_language END,
       CASE target_language WHEN 'zh' THEN 'zh-Hans' ELSE target_language END,
       CASE WHEN source_language = 'zh' OR target_language = 'zh' THEN NULL ELSE languages_confirmed_at END
FROM local_media_import_drafts;
INSERT INTO local_media_import_items_v6
    (id, draft_id, position, local_filename, byte_size, mime_hint, created_at,
     media_validation_status, media_validation_error, detected_mime_type,
     width_px, height_px, validated_at, validation_policy_version)
SELECT id, draft_id, position, local_filename, byte_size, mime_hint, created_at,
       media_validation_status, media_validation_error, detected_mime_type,
       width_px, height_px, validated_at, validation_policy_version
FROM local_media_import_items;
DROP TABLE local_media_import_items;
DROP TABLE local_media_import_drafts;
ALTER TABLE local_media_import_drafts_v6 RENAME TO local_media_import_drafts;
ALTER TABLE local_media_import_items_v6 RENAME TO local_media_import_items;
`);
            const violations = await database.getAllAsync<unknown>('PRAGMA foreign_key_check', []);

            if (violations.length > 0) throw new Error('localMediaImport.foreignKeyViolation');

            await database.execAsync('COMMIT;');
        } catch (error) {
            await database.execAsync('ROLLBACK;').catch(() => undefined);

            throw error;
        } finally {
            await database.execAsync('PRAGMA foreign_keys = ON;');
        }
    }

    await database.runAsync(
        `DELETE FROM local_media_import_items
         WHERE NOT EXISTS (
             SELECT 1 FROM local_media_import_drafts draft WHERE draft.id = local_media_import_items.draft_id
         )`,
        [],
    );

    const remainingViolations = await database.getAllAsync<unknown>('PRAGMA foreign_key_check(local_media_import_items)', []);

    if (remainingViolations.length > 0) throw new Error('localMediaImport.foreignKeyViolation');

    await advanceAppSchemaVersion(database, CURRENT_SCHEMA_VERSION);
}

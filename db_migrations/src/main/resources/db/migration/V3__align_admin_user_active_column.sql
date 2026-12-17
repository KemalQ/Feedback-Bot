-- Earlier manually-created schemas used `active`; the entity and V2 use `is_active`.
-- Rename in place when needed so existing account data is preserved.
DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = current_schema()
          AND table_name = 'admin_user'
          AND column_name = 'active'
    ) AND NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = current_schema()
          AND table_name = 'admin_user'
          AND column_name = 'is_active'
    ) THEN
        ALTER TABLE admin_user RENAME COLUMN active TO is_active;
    END IF;
END $$;

ALTER TABLE admin_user
    ADD COLUMN IF NOT EXISTS is_active BOOLEAN NOT NULL DEFAULT TRUE;

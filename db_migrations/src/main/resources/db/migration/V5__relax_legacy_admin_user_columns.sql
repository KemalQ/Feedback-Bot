-- Legacy manually-created admin_user tables may contain extra required fields
-- that the current application does not populate. Keep the column but let the
-- database default it for new accounts.
DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = current_schema()
          AND table_name = 'admin_user'
          AND column_name = 'email_verified'
    ) THEN
        ALTER TABLE admin_user ALTER COLUMN email_verified DROP NOT NULL;
    END IF;
END $$;

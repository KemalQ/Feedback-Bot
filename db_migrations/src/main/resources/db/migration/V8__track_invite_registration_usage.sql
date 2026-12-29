ALTER TABLE invite_token
    ADD COLUMN IF NOT EXISTS used_count BIGINT;

UPDATE invite_token
SET used_count = CASE WHEN used THEN 1 ELSE 0 END
WHERE used_count IS NULL;

UPDATE invite_token
SET used = TRUE
WHERE used_count > 0 AND used = FALSE;

ALTER TABLE invite_token
    ALTER COLUMN used_count TYPE BIGINT USING used_count::BIGINT,
    ALTER COLUMN used_count SET DEFAULT 0,
    ALTER COLUMN used_count SET NOT NULL;

-- Persist the invite while registration is in progress, then clear it after
-- successful registration so the database does not retain a user-token link.
ALTER TABLE app_user
    ADD COLUMN IF NOT EXISTS pending_invite_token_id BIGINT;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM pg_constraint
        WHERE conname = 'fk_app_user_pending_invite_token'
          AND conrelid = 'app_user'::regclass
    ) THEN
        ALTER TABLE app_user
            ADD CONSTRAINT fk_app_user_pending_invite_token
            FOREIGN KEY (pending_invite_token_id) REFERENCES invite_token(id);
    END IF;
END $$;

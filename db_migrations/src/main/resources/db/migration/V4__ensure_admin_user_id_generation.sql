-- Manual schemas may have an integer primary key without an identity/sequence.
-- Attach a sequence and advance it past existing IDs so Hibernate-generated inserts work.
DO $$
DECLARE
    sequence_name TEXT;
    max_id BIGINT;
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.columns
        WHERE table_schema = current_schema()
          AND table_name = 'admin_user'
          AND column_name = 'id'
          AND (is_identity = 'YES' OR column_default LIKE 'nextval(%')
    ) THEN
        sequence_name := pg_get_serial_sequence('admin_user', 'id');
        IF sequence_name IS NULL THEN
            sequence_name := current_schema() || '.admin_user_id_seq';
            EXECUTE format('CREATE SEQUENCE IF NOT EXISTS %s', sequence_name);
            EXECUTE format('ALTER TABLE admin_user ALTER COLUMN id SET DEFAULT nextval(%L::regclass)', sequence_name);
            EXECUTE format('ALTER SEQUENCE %s OWNED BY admin_user.id', sequence_name);
        END IF;

        EXECUTE 'SELECT MAX(id) FROM admin_user' INTO max_id;
        IF max_id IS NULL OR max_id < 1 THEN
            PERFORM setval(sequence_name::regclass, 1, false);
        ELSE
            PERFORM setval(sequence_name::regclass, max_id, true);
        END IF;
    END IF;
END $$;

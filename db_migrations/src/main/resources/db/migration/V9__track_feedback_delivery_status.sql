ALTER TABLE feedback_message
    ADD COLUMN IF NOT EXISTS google_sheets_status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    ADD COLUMN IF NOT EXISTS trello_status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    ADD COLUMN IF NOT EXISTS google_sheets_attempts INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS trello_attempts INTEGER NOT NULL DEFAULT 0;

UPDATE feedback_message
SET google_sheets_status = CASE
        WHEN google_doc_row_id IS NOT NULL THEN 'DELIVERED'
        ELSE 'PENDING'
    END,
    trello_status = CASE
        WHEN criticality < 4 OR criticality IS NULL THEN 'NOT_REQUIRED'
        WHEN trello_card_id IS NOT NULL THEN 'DELIVERED'
        ELSE 'PENDING'
    END;

CREATE INDEX IF NOT EXISTS idx_feedback_delivery_status
    ON feedback_message (google_sheets_status, trello_status, created_at);

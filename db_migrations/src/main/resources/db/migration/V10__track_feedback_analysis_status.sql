ALTER TABLE feedback_message
    ADD COLUMN IF NOT EXISTS analysis_status VARCHAR(32) NOT NULL DEFAULT 'ANALYZED',
    ADD COLUMN IF NOT EXISTS analysis_attempts INTEGER NOT NULL DEFAULT 1;

CREATE INDEX IF NOT EXISTS idx_feedback_analysis_status
    ON feedback_message (analysis_status, created_at);

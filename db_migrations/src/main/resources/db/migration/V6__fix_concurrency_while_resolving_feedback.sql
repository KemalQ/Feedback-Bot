--prevent concurrency while resolving feedback by admins

ALTER TABLE feedback_message
ADD COLUMN version BIGINT NOT NULL DEFAULT 0;

ALTER TABLE feedback_message
    ADD COLUMN resolved_by_admin_id BIGINT;

ALTER TABLE feedback_message
    ADD CONSTRAINT fk_feedback_resolved_by_admin
    FOREIGN KEY (resolved_by_admin_id) REFERENCES admin_user(id);

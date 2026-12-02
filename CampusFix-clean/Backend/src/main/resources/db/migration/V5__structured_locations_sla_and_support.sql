ALTER TABLE complaints
    ADD COLUMN building VARCHAR(100),
    ADD COLUMN floor VARCHAR(50),
    ADD COLUMN room VARCHAR(80),
    ADD COLUMN resolution_due_at DATETIME(6),
    ADD COLUMN reopen_until DATETIME(6),
    MODIFY COLUMN location VARCHAR(500) NOT NULL;

UPDATE complaints
SET resolution_due_at = CASE priority
    WHEN 'URGENT' THEN DATE_ADD(
        CASE WHEN created_at IS NULL OR created_at < '1000-01-01'
             THEN CURRENT_TIMESTAMP ELSE created_at END,
        INTERVAL 4 HOUR)
    WHEN 'HIGH' THEN DATE_ADD(
        CASE WHEN created_at IS NULL OR created_at < '1000-01-01'
             THEN CURRENT_TIMESTAMP ELSE created_at END,
        INTERVAL 24 HOUR)
    WHEN 'MEDIUM' THEN DATE_ADD(
        CASE WHEN created_at IS NULL OR created_at < '1000-01-01'
             THEN CURRENT_TIMESTAMP ELSE created_at END,
        INTERVAL 3 DAY)
    ELSE DATE_ADD(
        CASE WHEN created_at IS NULL OR created_at < '1000-01-01'
             THEN CURRENT_TIMESTAMP ELSE created_at END,
        INTERVAL 7 DAY)
END;

UPDATE complaints
SET reopen_until = DATE_ADD(
        CASE WHEN updated_at IS NULL OR updated_at < '1000-01-01'
             THEN CURRENT_TIMESTAMP ELSE updated_at END,
        INTERVAL 7 DAY)
WHERE status IN ('RESOLVED', 'CLOSED');

ALTER TABLE complaints
    MODIFY COLUMN resolution_due_at DATETIME(6) NOT NULL;

CREATE TABLE complaint_supports (
    id BIGINT NOT NULL AUTO_INCREMENT,
    complaint_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_complaint_support_user (complaint_id, user_id),
    KEY idx_complaint_supports_user (user_id),
    CONSTRAINT fk_complaint_supports_complaint
        FOREIGN KEY (complaint_id) REFERENCES complaints (id),
    CONSTRAINT fk_complaint_supports_user
        FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

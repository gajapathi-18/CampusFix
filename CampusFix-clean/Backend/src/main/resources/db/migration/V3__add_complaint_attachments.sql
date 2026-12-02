CREATE TABLE complaint_attachments (
    id BIGINT NOT NULL AUTO_INCREMENT,
    complaint_id BIGINT NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    content_type VARCHAR(50) NOT NULL,
    content LONGBLOB NOT NULL,
    PRIMARY KEY (id),
    KEY idx_complaint_attachments_complaint (complaint_id),
    CONSTRAINT fk_complaint_attachments_complaint
        FOREIGN KEY (complaint_id) REFERENCES complaints (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

ALTER TABLE complaints
    ADD COLUMN attachment_count INT NOT NULL DEFAULT 0;

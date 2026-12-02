CREATE TABLE departments (
    id BIGINT NOT NULL AUTO_INCREMENT,
    active BIT(1) NOT NULL,
    description VARCHAR(500),
    name VARCHAR(100) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_departments_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE users (
    id BIGINT NOT NULL AUTO_INCREMENT,
    active BIT(1) NOT NULL,
    email VARCHAR(150) NOT NULL,
    name VARCHAR(100) NOT NULL,
    password VARCHAR(255) NOT NULL,
    phone VARCHAR(15),
    role ENUM('ADMIN','MAINTENANCE','STAFF','STUDENT') NOT NULL,
    department_id BIGINT,
    PRIMARY KEY (id),
    UNIQUE KEY uk_users_email (email),
    KEY idx_users_department (department_id),
    CONSTRAINT fk_users_department
        FOREIGN KEY (department_id) REFERENCES departments (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE complaints (
    id BIGINT NOT NULL AUTO_INCREMENT,
    category VARCHAR(100) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    description VARCHAR(2000) NOT NULL,
    location VARCHAR(200) NOT NULL,
    priority ENUM('HIGH','LOW','MEDIUM','URGENT') NOT NULL,
    status ENUM('ASSIGNED','CLOSED','IN_PROGRESS','REJECTED','RESOLVED','SUBMITTED') NOT NULL,
    title VARCHAR(150) NOT NULL,
    updated_at DATETIME(6),
    department_id BIGINT,
    user_id BIGINT NOT NULL,
    PRIMARY KEY (id),
    KEY idx_complaints_department (department_id),
    KEY idx_complaints_user (user_id),
    CONSTRAINT fk_complaints_department
        FOREIGN KEY (department_id) REFERENCES departments (id),
    CONSTRAINT fk_complaints_user
        FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE assignments (
    id BIGINT NOT NULL AUTO_INCREMENT,
    assigned_at DATETIME(6),
    assigned_by BIGINT NOT NULL,
    complaint_id BIGINT NOT NULL,
    maintenance_user_id BIGINT NOT NULL,
    PRIMARY KEY (id),
    KEY idx_assignments_admin (assigned_by),
    KEY idx_assignments_complaint (complaint_id),
    KEY idx_assignments_maintenance_user (maintenance_user_id),
    CONSTRAINT fk_assignments_assigned_by
        FOREIGN KEY (assigned_by) REFERENCES users (id),
    CONSTRAINT fk_assignments_complaint
        FOREIGN KEY (complaint_id) REFERENCES complaints (id),
    CONSTRAINT fk_assignments_maintenance_user
        FOREIGN KEY (maintenance_user_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE status_history (
    id BIGINT NOT NULL AUTO_INCREMENT,
    changed_at DATETIME(6),
    new_status ENUM('ASSIGNED','CLOSED','IN_PROGRESS','REJECTED','RESOLVED','SUBMITTED') NOT NULL,
    old_status ENUM('ASSIGNED','CLOSED','IN_PROGRESS','REJECTED','RESOLVED','SUBMITTED') NOT NULL,
    remarks VARCHAR(500),
    changed_by BIGINT,
    complaint_id BIGINT NOT NULL,
    PRIMARY KEY (id),
    KEY idx_status_history_user (changed_by),
    KEY idx_status_history_complaint (complaint_id),
    CONSTRAINT fk_status_history_user
        FOREIGN KEY (changed_by) REFERENCES users (id),
    CONSTRAINT fk_status_history_complaint
        FOREIGN KEY (complaint_id) REFERENCES complaints (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE feedback (
    id BIGINT NOT NULL AUTO_INCREMENT,
    comment VARCHAR(1000),
    created_at DATETIME(6),
    rating INT NOT NULL,
    complaint_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_feedback_complaint (complaint_id),
    KEY idx_feedback_user (user_id),
    CONSTRAINT fk_feedback_complaint
        FOREIGN KEY (complaint_id) REFERENCES complaints (id),
    CONSTRAINT fk_feedback_user
        FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE escalations (
    id BIGINT NOT NULL AUTO_INCREMENT,
    escalated_at DATETIME(6),
    message VARCHAR(500) NOT NULL,
    complaint_id BIGINT NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_escalations_complaint (complaint_id),
    CONSTRAINT fk_escalations_complaint
        FOREIGN KEY (complaint_id) REFERENCES complaints (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE notifications (
    id BIGINT NOT NULL AUTO_INCREMENT,
    created_at DATETIME(6) NOT NULL,
    message VARCHAR(1000) NOT NULL,
    is_read BIT(1) NOT NULL,
    related_complaint_id BIGINT,
    title VARCHAR(150) NOT NULL,
    type VARCHAR(50),
    recipient_id BIGINT NOT NULL,
    PRIMARY KEY (id),
    KEY idx_notifications_recipient (recipient_id),
    CONSTRAINT fk_notifications_recipient
        FOREIGN KEY (recipient_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

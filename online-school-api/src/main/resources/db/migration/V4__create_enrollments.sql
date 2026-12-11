CREATE TABLE enrollments (
    id            BIGINT         NOT NULL AUTO_INCREMENT,
    student_id    VARCHAR(36)    NOT NULL,
    student_email VARCHAR(160)   NOT NULL,
    student_name  VARCHAR(120)   NOT NULL,
    course_id     BIGINT         NOT NULL,
    status        VARCHAR(20)    NOT NULL,
    price_paid    DECIMAL(10, 2) NOT NULL,
    created_at    DATETIME(6)    NOT NULL,
    CONSTRAINT pk_enrollments PRIMARY KEY (id),
    CONSTRAINT fk_enrollments_course FOREIGN KEY (course_id) REFERENCES courses (id),
    INDEX idx_enrollments_student (student_id),
    INDEX idx_enrollments_course_status (course_id, status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

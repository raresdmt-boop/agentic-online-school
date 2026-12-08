CREATE TABLE teachers (
    id        BIGINT       NOT NULL AUTO_INCREMENT,
    full_name VARCHAR(120) NOT NULL,
    email     VARCHAR(160) NOT NULL,
    CONSTRAINT pk_teachers PRIMARY KEY (id),
    CONSTRAINT uk_teachers_email UNIQUE (email)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

ALTER TABLE courses
    ADD COLUMN teacher_id BIGINT NOT NULL,
    ADD CONSTRAINT fk_courses_teacher FOREIGN KEY (teacher_id) REFERENCES teachers (id);

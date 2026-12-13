CREATE TABLE courses (
    id          BIGINT         NOT NULL AUTO_INCREMENT,
    title       VARCHAR(120)   NOT NULL,
    description TEXT           NULL,
    price       DECIMAL(10, 2) NOT NULL,
    capacity    INT            NOT NULL,
    created_at  DATETIME(6)    NOT NULL,
    h5_probe    VARCHAR(20),
    CONSTRAINT pk_courses PRIMARY KEY (id),
    CONSTRAINT uk_courses_title UNIQUE (title)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

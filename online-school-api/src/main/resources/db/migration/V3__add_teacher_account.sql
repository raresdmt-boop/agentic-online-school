ALTER TABLE teachers
    ADD COLUMN account_id VARCHAR(36) NULL,
    ADD CONSTRAINT uk_teachers_account_id UNIQUE (account_id);

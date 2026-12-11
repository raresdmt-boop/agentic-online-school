INSERT INTO teachers (full_name, email)
SELECT seed.full_name, seed.email
FROM (
    SELECT 'Ioana Marinescu' AS full_name, 'ioana.marinescu@school.example' AS email
    UNION ALL SELECT 'Radu Stanciu', 'radu.stanciu@school.example'
    UNION ALL SELECT 'Elena Dobre', 'elena.dobre@school.example'
    UNION ALL SELECT 'Mihai Barbu', 'mihai.barbu@school.example'
) AS seed
WHERE NOT EXISTS (SELECT 1 FROM teachers existing WHERE existing.email = seed.email);

INSERT INTO courses (title, description, price, capacity, created_at, teacher_id)
SELECT seed.title, seed.description, seed.price, seed.capacity, CURRENT_TIMESTAMP(6), teacher.id
FROM (
    SELECT 'Java Fundamentals' AS title, 'Syntax, types, control flow and collections.' AS description,
           199.00 AS price, 25 AS capacity, 'ioana.marinescu@school.example' AS teacher_email
    UNION ALL SELECT 'Java Streams and Lambdas', 'Functional style on collections and the Stream API.',
           149.00, 20, 'ioana.marinescu@school.example'
    UNION ALL SELECT 'Spring Boot REST APIs', 'Controllers, validation, error handling and tests.',
           249.00, 20, 'ioana.marinescu@school.example'
    UNION ALL SELECT 'SQL and MySQL Basics', 'Queries, joins, indexes and transactions.',
           129.00, 30, 'radu.stanciu@school.example'
    UNION ALL SELECT 'Database Design', 'Modeling tables, keys and migrations.',
           159.00, 18, 'radu.stanciu@school.example'
    UNION ALL SELECT 'Spring Data JPA', 'Entities, repositories, specifications and locking.',
           229.00, 15, 'radu.stanciu@school.example'
    UNION ALL SELECT 'React Basics', 'Components, state and effects.',
           179.00, 28, 'elena.dobre@school.example'
    UNION ALL SELECT 'TypeScript for Java Developers', 'Types, generics and tooling.',
           139.00, 24, 'elena.dobre@school.example'
    UNION ALL SELECT 'Testing with Playwright', 'End to end tests with a mocked API.',
           119.00, 12, 'elena.dobre@school.example'
    UNION ALL SELECT 'Docker for Developers', 'Images, compose files and local stacks.',
           99.00, 40, 'mihai.barbu@school.example'
    UNION ALL SELECT 'Keycloak and OAuth2', 'Realms, roles, tokens and resource servers.',
           219.00, 10, 'mihai.barbu@school.example'
    UNION ALL SELECT 'Git and Code Review', 'Branches, pull requests and review habits.',
           79.00, 35, 'mihai.barbu@school.example'
) AS seed
JOIN teachers teacher ON teacher.email = seed.teacher_email
WHERE NOT EXISTS (SELECT 1 FROM courses existing WHERE existing.title = seed.title);

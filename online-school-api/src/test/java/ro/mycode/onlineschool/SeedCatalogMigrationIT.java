package ro.mycode.onlineschool;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.testcontainers.mysql.MySQLContainer;

class SeedCatalogMigrationIT {

    private static Flyway flyway(MySQLContainer mysql, String target) {
        return Flyway.configure()
                .dataSource(mysql.getJdbcUrl(), mysql.getUsername(), mysql.getPassword())
                .locations("classpath:db/migration")
                .target(target)
                .load();
    }

    private static long count(Connection connection, String sql) throws SQLException {
        try (Statement statement = connection.createStatement(); ResultSet rows = statement.executeQuery(sql)) {
            rows.next();
            return rows.getLong(1);
        }
    }

    @Test
    void seedsFourTeachersAndTwelveCoursesWithTheirTeacherOnAnEmptyDatabase() throws Exception {
        try (MySQLContainer mysql = new MySQLContainer("mysql:8.4")) {
            // Arrange
            mysql.start();

            // Act
            flyway(mysql, "latest").migrate();

            // Assert
            try (Connection connection = DriverManager.getConnection(mysql.getJdbcUrl(), mysql.getUsername(),
                    mysql.getPassword())) {
                assertThat(count(connection, "select count(*) from teachers")).isEqualTo(4);
                assertThat(count(connection, "select count(*) from teachers where account_id is not null")).isZero();
                assertThat(count(connection, "select count(*) from courses")).isEqualTo(12);
                assertThat(count(connection, "select count(*) from courses c join teachers t on t.id = c.teacher_id"))
                        .isEqualTo(12);
                assertThat(count(connection, "select count(*) from courses where capacity < 1 or price <= 0"))
                        .isZero();
            }
        }
    }

    @Test
    void keepsTheExistingTeachersAndCoursesUntouchedAndSkipsWhatAlreadyExists() throws Exception {
        try (MySQLContainer mysql = new MySQLContainer("mysql:8.4")) {
            // Arrange
            mysql.start();
            flyway(mysql, "4").migrate();
            try (Connection connection = DriverManager.getConnection(mysql.getJdbcUrl(), mysql.getUsername(),
                    mysql.getPassword()); Statement statement = connection.createStatement()) {
                statement.executeUpdate("insert into teachers (full_name, email, account_id) values "
                        + "('Probe Teacher', 'prof@school.test', 'sub-probe'), "
                        + "('Existing Seed Teacher', 'radu.stanciu@school.example', 'sub-radu')");
                statement.executeUpdate("insert into courses (title, description, price, capacity, created_at, "
                        + "teacher_id) select 'Java Fundamentals', 'my own text', 1.00, 3, now(6), id "
                        + "from teachers where email = 'prof@school.test'");
                statement.executeUpdate("insert into courses (title, description, price, capacity, created_at, "
                        + "teacher_id) select 'Probe Course', 'probe', 5.00, 2, now(6), id "
                        + "from teachers where email = 'prof@school.test'");

                // Act
                flyway(mysql, "latest").migrate();

                // Assert
                assertThat(count(connection, "select count(*) from teachers")).isEqualTo(5);
                assertThat(count(connection, "select count(*) from courses")).isEqualTo(13);
                assertThat(count(connection, "select count(*) from teachers where full_name = "
                        + "'Existing Seed Teacher' and account_id = 'sub-radu'")).isEqualTo(1);
                assertThat(count(connection, "select count(*) from courses where title = 'Java Fundamentals' "
                        + "and description = 'my own text' and capacity = 3 and price = 1.00")).isEqualTo(1);
                assertThat(count(connection, "select count(*) from courses c join teachers t on t.id = c.teacher_id "
                        + "where c.title = 'Spring Data JPA' and t.email = 'radu.stanciu@school.example'"))
                        .isEqualTo(1);
                assertThat(count(connection, "select count(*) from flyway_schema_history where success = 1 "
                        + "and version = '5'")).isEqualTo(1);
            }
        }
    }

    @Test
    void isIdempotentWhenTheSeedRowsAlreadyExist() throws Exception {
        try (MySQLContainer mysql = new MySQLContainer("mysql:8.4")) {
            // Arrange
            mysql.start();
            flyway(mysql, "latest").migrate();
            try (Connection connection = DriverManager.getConnection(mysql.getJdbcUrl(), mysql.getUsername(),
                    mysql.getPassword()); Statement statement = connection.createStatement()) {
                statement.executeUpdate("delete from flyway_schema_history where version = '5'");

                // Act
                flyway(mysql, "latest").migrate();

                // Assert
                assertThat(count(connection, "select count(*) from teachers")).isEqualTo(4);
                assertThat(count(connection, "select count(*) from courses")).isEqualTo(12);
            }
        }
    }
}

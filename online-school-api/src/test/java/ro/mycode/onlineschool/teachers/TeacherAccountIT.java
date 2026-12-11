package ro.mycode.onlineschool.teachers;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import ro.mycode.onlineschool.TestcontainersConfiguration;
import ro.mycode.onlineschool.courses.repository.CourseRepository;
import ro.mycode.onlineschool.enrollments.repository.EnrollmentRepository;
import ro.mycode.onlineschool.teachers.model.Teacher;
import ro.mycode.onlineschool.teachers.repository.TeacherRepository;
import ro.mycode.onlineschool.teachers.service.TeacherAccountCommandService;
import ro.mycode.onlineschool.users.model.CurrentUser;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class TeacherAccountIT {

    @Autowired
    private TeacherAccountCommandService service;

    @Autowired
    private TeacherRepository teacherRepository;

    @Autowired
    private CourseRepository courseRepository;

    @Autowired
    private EnrollmentRepository enrollmentRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void cleanDatabase() {
        enrollmentRepository.deleteAll();
        courseRepository.deleteAll();
        teacherRepository.deleteAll();
    }

    @Test
    void v3AddsANullableUniqueAccountIdColumnAndFlywayRecordsItAsSuccessful() {
        // Act
        List<String> columns = jdbcTemplate.queryForList(
                "select concat(column_type, '/', is_nullable) from information_schema.columns "
                        + "where table_schema = database() and table_name = 'teachers' and column_name = 'account_id'",
                String.class);
        Integer unique = jdbcTemplate.queryForObject(
                "select count(*) from information_schema.statistics where table_schema = database() "
                        + "and table_name = 'teachers' and column_name = 'account_id' and non_unique = 0",
                Integer.class);
        Integer applied = jdbcTemplate.queryForObject(
                "select count(*) from flyway_schema_history where version = '3' and success = 1", Integer.class);

        // Assert
        assertThat(columns).containsExactly("varchar(36)/YES");
        assertThat(unique).isEqualTo(1);
        assertThat(applied).isEqualTo(1);
    }

    @Test
    void linksByEmailIgnoringCaseOnceAndThenFindsTheTeacherBySubEvenAfterTheEmailChanged() {
        // Arrange
        Teacher saved = teacherRepository.save(Teacher.builder().fullName("Prof Trei").email("prof3@school.test").build());
        CurrentUser user = new CurrentUser("sub-prof3", "PROF3@school.test", "Prof Trei");

        // Act
        Teacher linked = service.findOrLinkTeacher(user).orElseThrow();
        Teacher stored = teacherRepository.findById(saved.getId()).orElseThrow();
        stored.setEmail("changed@school.test");
        teacherRepository.save(stored);
        Teacher again = service.findOrLinkTeacher(user).orElseThrow();

        // Assert
        assertThat(linked.getId()).isEqualTo(saved.getId());
        assertThat(teacherRepository.findById(saved.getId()).orElseThrow().getAccountId()).isEqualTo("sub-prof3");
        assertThat(again.getId()).isEqualTo(saved.getId());
    }

    @Test
    void doesNotStealARecordLinkedToAnotherAccount() {
        // Arrange
        teacherRepository.save(Teacher.builder().fullName("Prof Unu").email("prof@school.test")
                .accountId("sub-first").build());

        // Act + Assert
        assertThat(service.findOrLinkTeacher(new CurrentUser("sub-second", "prof@school.test", "x"))).isEmpty();
    }
}

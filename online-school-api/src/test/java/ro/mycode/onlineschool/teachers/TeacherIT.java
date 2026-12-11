package ro.mycode.onlineschool.teachers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import ro.mycode.onlineschool.TestcontainersConfiguration;
import ro.mycode.onlineschool.courses.model.Course;
import ro.mycode.onlineschool.courses.repository.CourseRepository;
import ro.mycode.onlineschool.teachers.model.Teacher;
import ro.mycode.onlineschool.teachers.repository.TeacherRepository;
import ro.mycode.onlineschool.enrollments.repository.EnrollmentRepository;
import ro.mycode.onlineschool.support.AuthSupport;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class TeacherIT {

    private static final String ANA_JSON = """
            {"fullName": "Ana Pop", "email": "ana@school.test"}
            """;

    private final AuthSupport auth = new AuthSupport();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CourseRepository courseRepository;

    @Autowired
    private EnrollmentRepository enrollmentRepository;

    @Autowired
    private TeacherRepository teacherRepository;

    @BeforeEach
    void cleanDatabase() {
        enrollmentRepository.deleteAll();
        courseRepository.deleteAll();
        teacherRepository.deleteAll();
    }

    @Test
    void createStoresTeacherAndReturnsItsLocation() throws Exception {
        // Act
        String location = mockMvc.perform(post("/api/teachers").header(HttpHeaders.AUTHORIZATION, adminBearer())
                        .contentType(MediaType.APPLICATION_JSON).content(ANA_JSON))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getHeader(HttpHeaders.LOCATION);

        // Assert
        mockMvc.perform(get(location))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Ana Pop"))
                .andExpect(jsonPath("$.email").value("ana@school.test"));
    }

    @Test
    void createReturns409WhenEmailDiffersOnlyByCase() throws Exception {
        // Arrange
        saveTeacher("Ana Pop", "ANA@school.test");

        // Act + Assert
        mockMvc.perform(post("/api/teachers")
                        .header(HttpHeaders.AUTHORIZATION, adminBearer())
                        .contentType(MediaType.APPLICATION_JSON).content(ANA_JSON))
                .andExpect(status().isConflict())
                .andExpect(header().doesNotExist(HttpHeaders.LOCATION));
        assertThat(teacherRepository.count()).isEqualTo(1);
    }

    @Test
    void findAllReturnsTeachersSortedByName() throws Exception {
        // Arrange
        saveTeacher("Dan Ilie", "dan@school.test");
        saveTeacher("Ana Pop", "ana@school.test");

        // Act + Assert
        mockMvc.perform(get("/api/teachers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].fullName").value("Ana Pop"))
                .andExpect(jsonPath("$[1].fullName").value("Dan Ilie"));
    }

    @Test
    void updateChangesStoredTeacher() throws Exception {
        // Arrange
        Teacher ana = saveTeacher("Ana Pop", "ana@school.test");
        String updateJson = """
                {"fullName": "Ana Maria Pop", "email": "ana@school.test"}
                """;

        // Act
        mockMvc.perform(put("/api/teachers/" + ana.getId()).header(HttpHeaders.AUTHORIZATION, adminBearer())
                        .contentType(MediaType.APPLICATION_JSON).content(updateJson))
                .andExpect(status().isOk());

        // Assert
        assertThat(teacherRepository.findById(ana.getId()).orElseThrow().getFullName()).isEqualTo("Ana Maria Pop");
    }

    @Test
    void deleteReturns409WhileTeacherHasCoursesAndKeepsTheTeacher() throws Exception {
        // Arrange
        Teacher ana = saveTeacher("Ana Pop", "ana@school.test");
        courseRepository.save(Course.builder()
                .title("Java")
                .price(new BigDecimal("100.00"))
                .capacity(5)
                .teacher(ana)
                .build());

        // Act + Assert
        mockMvc.perform(delete("/api/teachers/" + ana.getId()).header(HttpHeaders.AUTHORIZATION, adminBearer()))
                .andExpect(status().isConflict());
        assertThat(teacherRepository.existsById(ana.getId())).isTrue();
    }

    @Test
    void deleteRemovesTeacherWithoutCourses() throws Exception {
        // Arrange
        Teacher ana = saveTeacher("Ana Pop", "ana@school.test");

        // Act + Assert
        mockMvc.perform(delete("/api/teachers/" + ana.getId()).header(HttpHeaders.AUTHORIZATION, adminBearer()))
                .andExpect(status().isNoContent());
        assertThat(teacherRepository.count()).isZero();
    }

    @Test
    void teacherCreatedWithUppercaseEmailIsLinkedToTheLowercaseEmailOfTheToken() throws Exception {
        // Arrange
        String location = mockMvc.perform(post("/api/teachers").header(HttpHeaders.AUTHORIZATION, adminBearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\": \"Prof Trei\", \"email\": \"Prof3@School.Test\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getHeader(HttpHeaders.LOCATION);
        long teacherId = Long.parseLong(location.substring(location.lastIndexOf('/') + 1));
        mockMvc.perform(post("/api/courses").header(HttpHeaders.AUTHORIZATION, adminBearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"Curs Trei\", \"description\": \"d\", \"price\": 100, "
                                + "\"capacity\": 5, \"teacherId\": " + teacherId + "}"))
                .andExpect(status().isCreated());

        // Act + Assert
        mockMvc.perform(get("/api/teaching/courses")
                        .header(HttpHeaders.AUTHORIZATION, AuthSupport.bearer(auth.thirdTeacherToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    private String adminBearer() {
        return AuthSupport.bearer(auth.adminToken());
    }

    private Teacher saveTeacher(String fullName, String email) {
        return teacherRepository.save(Teacher.builder().fullName(fullName).email(email).build());
    }
}

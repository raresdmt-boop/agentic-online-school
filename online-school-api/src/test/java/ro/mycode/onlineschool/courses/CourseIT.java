package ro.mycode.onlineschool.courses;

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
class CourseIT {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CourseRepository courseRepository;

    @Autowired
    private EnrollmentRepository enrollmentRepository;

    @Autowired
    private TeacherRepository teacherRepository;

    private final AuthSupport auth = new AuthSupport();

    private Teacher ana;

    @BeforeEach
    void cleanDatabase() {
        enrollmentRepository.deleteAll();
        courseRepository.deleteAll();
        teacherRepository.deleteAll();
        ana = saveTeacher("Ana Pop", "ana@school.test");
    }

    @Test
    void createPersistsCourseAndReturns201() throws Exception {
        // Act
        mockMvc.perform(post("/api/courses")
                        .header(HttpHeaders.AUTHORIZATION, adminBearer())
                        .contentType(MediaType.APPLICATION_JSON).content(javaJson(ana.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.availableSeats").value(5))
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.teacher.email").value("ana@school.test"));

        // Assert
        Course stored = courseRepository.findById(courseRepository.findAll().getFirst().getId()).orElseThrow();
        assertThat(stored.getTitle()).isEqualTo("Java F1");
        assertThat(stored.getDescription()).isEqualTo("Intro to Java");
        assertThat(stored.getPrice()).isEqualByComparingTo("100.00");
        assertThat(stored.getCapacity()).isEqualTo(5);
        assertThat(stored.getTeacher().getId()).isEqualTo(ana.getId());
    }

    @Test
    void createReturnsLocationOfTheStoredCourse() throws Exception {
        // Act
        String location = mockMvc.perform(post("/api/courses").header(HttpHeaders.AUTHORIZATION, adminBearer())
                        .contentType(MediaType.APPLICATION_JSON).content(javaJson(ana.getId())))
                .andExpect(status().isCreated())
                .andExpect(header().exists(HttpHeaders.LOCATION))
                .andReturn().getResponse().getHeader(HttpHeaders.LOCATION);

        // Assert
        mockMvc.perform(get(location))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Java F1"))
                .andExpect(jsonPath("$.teacher.fullName").value("Ana Pop"));
    }

    @Test
    void createReturns409WhenTitleAlreadyExists() throws Exception {
        // Arrange
        saveCourse("Java F1", "100.00", ana);

        // Act + Assert
        mockMvc.perform(post("/api/courses")
                        .header(HttpHeaders.AUTHORIZATION, adminBearer())
                        .contentType(MediaType.APPLICATION_JSON).content(javaJson(ana.getId())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Course with title 'Java F1' already exists"));
        assertThat(courseRepository.count()).isEqualTo(1);
    }

    @Test
    void createReturns404WhenTeacherDoesNotExist() throws Exception {
        // Act + Assert
        mockMvc.perform(post("/api/courses")
                        .header(HttpHeaders.AUTHORIZATION, adminBearer())
                        .contentType(MediaType.APPLICATION_JSON).content(javaJson(999999L)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Teacher with id 999999 was not found"));
        assertThat(courseRepository.count()).isZero();
    }

    @Test
    void searchSortsByTitleByDefault() throws Exception {
        // Arrange
        saveCourse("Spring Boot", "150.00", ana);
        saveCourse("Java F1", "100.00", ana);

        // Act + Assert
        mockMvc.perform(get("/api/courses"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value("Java F1"))
                .andExpect(jsonPath("$.content[1].title").value("Spring Boot"))
                .andExpect(jsonPath("$.content[0].teacher.fullName").value("Ana Pop"))
                .andExpect(jsonPath("$.size").value(12))
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    void searchFiltersByTitleIgnoringCaseAndByTeacher() throws Exception {
        // Arrange
        Teacher dan = saveTeacher("Dan Ilie", "dan@school.test");
        saveCourse("Java Basics", "100.00", ana);
        saveCourse("Advanced JAVA", "200.00", dan);
        saveCourse("Spring Boot", "150.00", dan);

        // Act + Assert
        mockMvc.perform(get("/api/courses").param("search", " java "))
                .andExpect(jsonPath("$.totalElements").value(2));
        mockMvc.perform(get("/api/courses").param("search", "java").param("teacherId", dan.getId().toString()))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Advanced JAVA"));
        mockMvc.perform(get("/api/courses").param("teacherId", "999999"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void searchTreatsLikeWildcardsAsPlainText() throws Exception {
        // Arrange
        saveCourse("100% Java", "100.00", ana);
        saveCourse("snake_case", "100.00", ana);
        saveCourse("Spring Boot", "150.00", ana);

        // Act + Assert
        mockMvc.perform(get("/api/courses").param("search", "%"))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].title").value("100% Java"));
        mockMvc.perform(get("/api/courses").param("search", "_"))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].title").value("snake_case"));
    }

    @Test
    void searchSortsAndPagesInTheDatabase() throws Exception {
        // Arrange
        saveCourse("Cheap", "10.00", ana);
        saveCourse("Expensive", "300.00", ana);
        saveCourse("Medium", "100.00", ana);

        // Act + Assert
        mockMvc.perform(get("/api/courses")
                        .param("sort", "price").param("direction", "desc").param("size", "2").param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Cheap"))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2));
    }

    @Test
    void updateChangesStoredCourse() throws Exception {
        // Arrange
        Teacher dan = saveTeacher("Dan Ilie", "dan@school.test");
        Course spring = saveCourse("Spring Boot", "150.00", ana);
        String updateJson = """
                {"title": "Spring Boot", "description": "REST APIs", "price": 99.50, "capacity": 7, "teacherId": %d}
                """.formatted(dan.getId());

        // Act
        mockMvc.perform(put("/api/courses/" + spring.getId()).header(HttpHeaders.AUTHORIZATION, adminBearer())
                        .contentType(MediaType.APPLICATION_JSON).content(updateJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.teacher.fullName").value("Dan Ilie"));

        // Assert
        Course updated = courseRepository.findById(spring.getId()).orElseThrow();
        assertThat(updated.getDescription()).isEqualTo("REST APIs");
        assertThat(updated.getPrice()).isEqualByComparingTo("99.50");
        assertThat(updated.getCapacity()).isEqualTo(7);
        assertThat(updated.getTeacher().getId()).isEqualTo(dan.getId());
    }

    @Test
    void deleteRemovesCourseAndSecondDeleteReturns404() throws Exception {
        // Arrange
        Course spring = saveCourse("Spring Boot", "150.00", ana);

        // Act + Assert
        mockMvc.perform(delete("/api/courses/" + spring.getId()).header(HttpHeaders.AUTHORIZATION, adminBearer()))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/courses/" + spring.getId()).header(HttpHeaders.AUTHORIZATION, adminBearer()))
                .andExpect(status().isNotFound());
        assertThat(courseRepository.count()).isZero();
        assertThat(teacherRepository.count()).isEqualTo(1);
    }

    private String adminBearer() {
        return AuthSupport.bearer(auth.adminToken());
    }

    private static String javaJson(Long teacherId) {
        return """
                {"title": "Java F1", "description": "Intro to Java", "price": 100.00, "capacity": 5, "teacherId": %d}
                """.formatted(teacherId);
    }

    private Teacher saveTeacher(String fullName, String email) {
        return teacherRepository.save(Teacher.builder().fullName(fullName).email(email).build());
    }

    private Course saveCourse(String title, String price, Teacher teacher) {
        return courseRepository.save(Course.builder()
                .title(title)
                .price(new BigDecimal(price))
                .capacity(5)
                .teacher(teacher)
                .build());
    }
}

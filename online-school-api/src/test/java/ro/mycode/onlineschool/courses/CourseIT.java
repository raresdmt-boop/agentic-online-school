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

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class CourseIT {

    private static final String JAVA_JSON = """
            {"title": "Java F1", "description": "Intro to Java", "price": 100.00, "capacity": 5}
            """;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CourseRepository courseRepository;

    @BeforeEach
    void cleanDatabase() {
        courseRepository.deleteAll();
    }

    @Test
    void createPersistsCourseAndReturns201() throws Exception {
        // Act
        mockMvc.perform(post("/api/courses").contentType(MediaType.APPLICATION_JSON).content(JAVA_JSON))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.availableSeats").value(5))
                .andExpect(jsonPath("$.createdAt").isNotEmpty());

        // Assert
        Course saved = courseRepository.findAll().getFirst();
        assertThat(saved.getTitle()).isEqualTo("Java F1");
        assertThat(saved.getDescription()).isEqualTo("Intro to Java");
        assertThat(saved.getPrice()).isEqualByComparingTo("100.00");
        assertThat(saved.getCapacity()).isEqualTo(5);
    }

    @Test
    void createReturnsLocationOfTheStoredCourse() throws Exception {
        // Act
        String location = mockMvc.perform(post("/api/courses")
                        .contentType(MediaType.APPLICATION_JSON).content(JAVA_JSON))
                .andExpect(status().isCreated())
                .andExpect(header().exists(HttpHeaders.LOCATION))
                .andReturn().getResponse().getHeader(HttpHeaders.LOCATION);

        // Assert
        mockMvc.perform(get(location))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Java F1"));
    }

    @Test
    void createReturns409WhenTitleAlreadyExists() throws Exception {
        // Arrange
        saveCourse("Java F1", "100.00", 5);

        // Act + Assert
        mockMvc.perform(post("/api/courses").contentType(MediaType.APPLICATION_JSON).content(JAVA_JSON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Course with title 'Java F1' already exists"));
        assertThat(courseRepository.count()).isEqualTo(1);
    }

    @Test
    void findAllReturnsCoursesSortedByTitle() throws Exception {
        // Arrange
        saveCourse("Spring Boot", "150.00", 10);
        saveCourse("Java F1", "100.00", 5);

        // Act + Assert
        mockMvc.perform(get("/api/courses"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Java F1"))
                .andExpect(jsonPath("$[1].title").value("Spring Boot"));
    }

    @Test
    void updateChangesStoredCourse() throws Exception {
        // Arrange
        Course spring = saveCourse("Spring Boot", "150.00", 10);
        String updateJson = """
                {"title": "Spring Boot", "description": "REST APIs", "price": 99.50, "capacity": 7}
                """;

        // Act
        mockMvc.perform(put("/api/courses/" + spring.getId())
                        .contentType(MediaType.APPLICATION_JSON).content(updateJson))
                .andExpect(status().isOk());

        // Assert
        Course updated = courseRepository.findById(spring.getId()).orElseThrow();
        assertThat(updated.getDescription()).isEqualTo("REST APIs");
        assertThat(updated.getPrice()).isEqualByComparingTo("99.50");
        assertThat(updated.getCapacity()).isEqualTo(7);
    }

    @Test
    void deleteRemovesCourseAndSecondDeleteReturns404() throws Exception {
        // Arrange
        Course spring = saveCourse("Spring Boot", "150.00", 10);

        // Act + Assert
        mockMvc.perform(delete("/api/courses/" + spring.getId()))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/courses/" + spring.getId()))
                .andExpect(status().isNotFound());
        assertThat(courseRepository.count()).isZero();
    }

    private Course saveCourse(String title, String price, int capacity) {
        return courseRepository.save(Course.builder()
                .title(title)
                .price(new BigDecimal(price))
                .capacity(capacity)
                .build());
    }
}

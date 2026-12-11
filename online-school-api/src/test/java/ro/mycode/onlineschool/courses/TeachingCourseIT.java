package ro.mycode.onlineschool.courses;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import ro.mycode.onlineschool.TestcontainersConfiguration;
import ro.mycode.onlineschool.courses.model.Course;
import ro.mycode.onlineschool.courses.repository.CourseRepository;
import ro.mycode.onlineschool.enrollments.repository.EnrollmentRepository;
import ro.mycode.onlineschool.support.AuthSupport;
import ro.mycode.onlineschool.teachers.model.Teacher;
import ro.mycode.onlineschool.teachers.repository.TeacherRepository;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class TeachingCourseIT {

    private final AuthSupport auth = new AuthSupport();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CourseRepository courseRepository;

    @Autowired
    private EnrollmentRepository enrollmentRepository;

    @Autowired
    private TeacherRepository teacherRepository;

    private Teacher prof;
    private Teacher prof3;

    @BeforeEach
    void seed() {
        enrollmentRepository.deleteAll();
        courseRepository.deleteAll();
        teacherRepository.deleteAll();
        prof = teacherRepository.save(Teacher.builder().fullName("Prof Unu").email(AuthSupport.TEACHER_EMAIL).build());
        prof3 = teacherRepository.save(Teacher.builder().fullName("Prof Trei").email("Prof3@School.Test").build());
        saveCourse("Java Basics", prof);
        saveCourse("Spring Boot", prof);
        saveCourse("Kotlin", prof3);
    }

    @Test
    void returnsOnlyTheCoursesOfTheCallingTeacherSortedByTitleAndLinksTheRecord() throws Exception {
        // Act + Assert
        mockMvc.perform(mine(auth.teacherToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].title").value("Java Basics"))
                .andExpect(jsonPath("$.content[1].title").value("Spring Boot"))
                .andExpect(jsonPath("$.content[0].teacher.id").value(prof.getId()))
                .andExpect(jsonPath("$.content[1].teacher.id").value(prof.getId()));
        assertThat(teacherRepository.findById(prof.getId()).orElseThrow().getAccountId()).isNotBlank();
    }

    @Test
    void ignoresTeacherIdAndAppliesSearchPagingAndSort() throws Exception {
        // Act + Assert
        mockMvc.perform(mine(auth.teacherToken()).param("teacherId", prof3.getId().toString())
                        .param("size", "1").param("direction", "desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Spring Boot"))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(2));
        mockMvc.perform(mine(auth.teacherToken()).param("search", "JAVA"))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void linksByEmailIgnoringCase() throws Exception {
        // Act + Assert (record Prof3@School.Test, token prof3@school.test)
        mockMvc.perform(mine(auth.thirdTeacherToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Kotlin"));
    }

    @Test
    void teacherWithoutARecordGets200WithAnEmptyPage() throws Exception {
        // Act + Assert (prof2 has no record)
        mockMvc.perform(mine(auth.otherTeacherToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.content.length()").value(0));
    }

    @Test
    void studentAndAdminGet403AndAnonymousGets401() throws Exception {
        // Act + Assert
        mockMvc.perform(mine(auth.studentToken())).andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        mockMvc.perform(mine(auth.adminToken())).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/teaching/courses")).andExpect(status().isUnauthorized());
    }

    @Test
    void invalidParametersGet400() throws Exception {
        // Act + Assert
        mockMvc.perform(mine(auth.teacherToken()).param("size", "0")).andExpect(status().isBadRequest());
    }

    private MockHttpServletRequestBuilder mine(String token) {
        return get("/api/teaching/courses").header(HttpHeaders.AUTHORIZATION, AuthSupport.bearer(token));
    }

    private void saveCourse(String title, Teacher teacher) {
        courseRepository.save(Course.builder().title(title).description("d")
                .price(new BigDecimal("100.00")).capacity(5).teacher(teacher).build());
    }
}

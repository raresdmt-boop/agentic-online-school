package ro.mycode.onlineschool.courses;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
class CourseOwnershipIT {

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
    private Course profCourse;
    private Course prof3Course;

    @BeforeEach
    void seed() {
        enrollmentRepository.deleteAll();
        courseRepository.deleteAll();
        teacherRepository.deleteAll();
        prof = teacherRepository.save(Teacher.builder().fullName("Prof Unu").email(AuthSupport.TEACHER_EMAIL).build());
        prof3 = teacherRepository.save(Teacher.builder().fullName("Prof Trei")
                .email("Prof3@School.Test").build());
        profCourse = saveCourse("Prof Course", prof);
        prof3Course = saveCourse("Prof3 Course", prof3);
    }

    @Test
    void teacherUpdatesOwnCourseAndGets200AndTheRecordGetsLinked() throws Exception {
        // Act
        mockMvc.perform(updateAs(auth.teacherToken(), profCourse.getId(), "Renamed", prof.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Renamed"));

        // Assert
        assertThat(courseRepository.findById(profCourse.getId()).orElseThrow().getTitle()).isEqualTo("Renamed");
        assertThat(teacherRepository.findById(prof.getId()).orElseThrow().getAccountId()).isNotBlank();
    }

    @Test
    void teacherCannotUpdateAnotherTeachersCourseAndNothingChanges() throws Exception {
        // Act + Assert
        mockMvc.perform(updateAs(auth.teacherToken(), prof3Course.getId(), "Hijacked", prof.getId()))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.detail").value("You can only modify your own courses"));
        assertThat(courseRepository.findById(prof3Course.getId()).orElseThrow().getTitle()).isEqualTo("Prof3 Course");
    }

    @Test
    void teacherCannotChangeTheTeacherOfOwnCourseAndNothingChanges() throws Exception {
        // Act + Assert
        mockMvc.perform(updateAs(auth.teacherToken(), profCourse.getId(), "Moved", prof3.getId()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("A teacher cannot change the teacher of a course"));
        Course stored = courseRepository.findById(profCourse.getId()).orElseThrow();
        assertThat(stored.getTitle()).isEqualTo("Prof Course");
        assertThat(stored.getTeacher().getId()).isEqualTo(prof.getId());
    }

    @Test
    void missingCourseAnswers404BeforeAny403() throws Exception {
        // Act + Assert
        mockMvc.perform(updateAs(auth.teacherToken(), 999999L, "Nope", prof3.getId()))
                .andExpect(status().isNotFound());
    }

    @Test
    void teacherWithoutARecordGets403AndLinksNothing() throws Exception {
        // Act + Assert (prof2 has no Teacher record)
        mockMvc.perform(updateAs(auth.otherTeacherToken(), profCourse.getId(), "Nope", prof.getId()))
                .andExpect(status().isForbidden());
        assertThat(teacherRepository.findAll()).allMatch(t -> t.getAccountId() == null);
    }

    @Test
    void linkSurvivesARejectedRequestAndKeepsWorkingAfterTheEmailChanges() throws Exception {
        // Arrange: first request is rejected (403) but must still link the record
        mockMvc.perform(updateAs(auth.teacherToken(), prof3Course.getId(), "Nope", prof.getId()))
                .andExpect(status().isForbidden());
        Teacher stored = teacherRepository.findById(prof.getId()).orElseThrow();
        assertThat(stored.getAccountId()).isNotBlank();
        stored.setEmail("changed@school.test");
        teacherRepository.save(stored);

        // Act + Assert
        mockMvc.perform(updateAs(auth.teacherToken(), profCourse.getId(), "Still mine", prof.getId()))
                .andExpect(status().isOk());
    }

    @Test
    void usersMeDoesNotLinkTheRecord() throws Exception {
        // Act
        mockMvc.perform(get("/api/users/me")
                        .header(HttpHeaders.AUTHORIZATION, AuthSupport.bearer(auth.teacherToken())))
                .andExpect(status().isOk());

        // Assert
        assertThat(teacherRepository.findById(prof.getId()).orElseThrow().getAccountId()).isNull();
    }

    @Test
    void teacherLinksByEmailWithDifferentCase() throws Exception {
        // Act + Assert (record has Prof3@School.Test, token has prof3@school.test)
        mockMvc.perform(updateAs(auth.thirdTeacherToken(), prof3Course.getId(), "Trei Renamed", prof3.getId()))
                .andExpect(status().isOk());
    }

    @Test
    void adminStillUpdatesAnyCourseAndStudentIsStillForbidden() throws Exception {
        // Act + Assert
        mockMvc.perform(updateAs(auth.adminToken(), prof3Course.getId(), "By Admin", prof.getId()))
                .andExpect(status().isOk());
        mockMvc.perform(updateAs(auth.studentToken(), prof3Course.getId(), "By Student", prof.getId()))
                .andExpect(status().isForbidden());
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder updateAs(
            String token, Long courseId, String title, Long teacherId) {
        return put("/api/courses/" + courseId)
                .header(HttpHeaders.AUTHORIZATION, AuthSupport.bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\": \"%s\", \"description\": \"d\", \"price\": 100, \"capacity\": 5, \"teacherId\": %d}"
                        .formatted(title, teacherId));
    }

    private Course saveCourse(String title, Teacher teacher) {
        return courseRepository.save(Course.builder().title(title).description("d")
                .price(new BigDecimal("100.00")).capacity(5).teacher(teacher).build());
    }
}

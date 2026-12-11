package ro.mycode.onlineschool.enrollments;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import ro.mycode.onlineschool.TestcontainersConfiguration;
import ro.mycode.onlineschool.courses.model.Course;
import ro.mycode.onlineschool.courses.repository.CourseRepository;
import ro.mycode.onlineschool.enrollments.model.Enrollment;
import ro.mycode.onlineschool.enrollments.model.EnrollmentStatus;
import ro.mycode.onlineschool.enrollments.repository.EnrollmentRepository;
import ro.mycode.onlineschool.support.AuthSupport;
import ro.mycode.onlineschool.teachers.model.Teacher;
import ro.mycode.onlineschool.teachers.repository.TeacherRepository;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class TeachingEnrollmentIT {

    private final AuthSupport auth = new AuthSupport();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CourseRepository courseRepository;

    @Autowired
    private TeacherRepository teacherRepository;

    @Autowired
    private EnrollmentRepository enrollmentRepository;

    private Course javaCourse;
    private Course springCourse;
    private Course foreignCourse;
    private Enrollment javaFirst;
    private Enrollment javaSecond;
    private Enrollment springOne;
    private Enrollment foreignOne;

    @BeforeEach
    void seed() {
        enrollmentRepository.deleteAll();
        courseRepository.deleteAll();
        teacherRepository.deleteAll();
        Teacher prof = teacherRepository.save(Teacher.builder().fullName("Prof Unu")
                .email(AuthSupport.TEACHER_EMAIL).build());
        Teacher prof2 = teacherRepository.save(Teacher.builder().fullName("Prof Doi")
                .email(AuthSupport.OTHER_TEACHER_EMAIL).build());
        javaCourse = course("Java F4", prof);
        springCourse = course("Spring F4", prof);
        foreignCourse = course("Foreign F4", prof2);
        javaFirst = enrollment(javaCourse, "sub-1", EnrollmentStatus.ACTIVE);
        javaSecond = enrollment(javaCourse, "sub-2", EnrollmentStatus.COMPLETED);
        springOne = enrollment(springCourse, "sub-3", EnrollmentStatus.ACTIVE);
        foreignOne = enrollment(foreignCourse, "sub-4", EnrollmentStatus.ACTIVE);
    }

    private Course course(String title, Teacher teacher) {
        return courseRepository.save(Course.builder().title(title).description("d")
                .price(new BigDecimal("100.00")).capacity(10).teacher(teacher).build());
    }

    private Enrollment enrollment(Course course, String studentId, EnrollmentStatus status) {
        return enrollmentRepository.save(Enrollment.builder().studentId(studentId)
                .studentEmail(studentId + "@school.test").studentName(studentId).course(course).status(status)
                .pricePaid(course.getPrice()).build());
    }

    private MockHttpServletRequestBuilder as(String token, MockHttpServletRequestBuilder request) {
        return request.header(HttpHeaders.AUTHORIZATION, AuthSupport.bearer(token));
    }

    private EnrollmentStatus statusOf(Enrollment enrollment) {
        return enrollmentRepository.findById(enrollment.getId()).orElseThrow().getStatus();
    }

    @Test
    void theTeacherSeesOnlyTheEnrollmentsInHisCoursesNewestFirst() throws Exception {
        // Act + Assert
        mockMvc.perform(as(auth.teacherToken(), get("/api/teaching/enrollments")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.content[0].id").value(springOne.getId()))
                .andExpect(jsonPath("$.content[1].id").value(javaSecond.getId()))
                .andExpect(jsonPath("$.content[2].id").value(javaFirst.getId()))
                .andExpect(jsonPath("$.content[?(@.courseId==" + foreignCourse.getId() + ")]").isEmpty());
    }

    @Test
    void courseIdAndStatusFiltersNarrowTheListAndPagingCountsTheMatches() throws Exception {
        // Act + Assert
        mockMvc.perform(as(auth.teacherToken(), get("/api/teaching/enrollments")
                        .param("courseId", String.valueOf(javaCourse.getId()))))
                .andExpect(jsonPath("$.totalElements").value(2));
        mockMvc.perform(as(auth.teacherToken(), get("/api/teaching/enrollments").param("status", "ACTIVE")))
                .andExpect(jsonPath("$.totalElements").value(2));
        mockMvc.perform(as(auth.teacherToken(), get("/api/teaching/enrollments")
                        .param("courseId", String.valueOf(javaCourse.getId())).param("status", "ACTIVE")))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(javaFirst.getId()));
        mockMvc.perform(as(auth.teacherToken(), get("/api/teaching/enrollments").param("size", "2").param("page", "1")))
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2));
    }

    @Test
    void aCourseOfAnotherTeacherInTheFilterGivesAnEmptyPage() throws Exception {
        // Act + Assert
        mockMvc.perform(as(auth.teacherToken(), get("/api/teaching/enrollments")
                        .param("courseId", String.valueOf(foreignCourse.getId()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.content.length()").value(0));
    }

    @Test
    void invalidParametersGive400() throws Exception {
        // Act + Assert
        mockMvc.perform(as(auth.teacherToken(), get("/api/teaching/enrollments").param("status", "DONE")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(as(auth.teacherToken(), get("/api/teaching/enrollments").param("size", "51")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(as(auth.teacherToken(), get("/api/teaching/enrollments").param("page", "-1")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void theTeacherCompletesAnActiveEnrollmentInHisCourse() throws Exception {
        // Act + Assert
        mockMvc.perform(as(auth.teacherToken(), patch("/api/teaching/enrollments/" + javaFirst.getId() + "/complete")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));
        assertThat(statusOf(javaFirst)).isEqualTo(EnrollmentStatus.COMPLETED);
    }

    @Test
    void completingTwiceGives409AndKeepsTheEnrollmentCompleted() throws Exception {
        // Arrange
        mockMvc.perform(as(auth.teacherToken(), patch("/api/teaching/enrollments/" + javaFirst.getId() + "/complete")))
                .andExpect(status().isOk());

        // Act + Assert
        mockMvc.perform(as(auth.teacherToken(), patch("/api/teaching/enrollments/" + javaFirst.getId() + "/complete")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Enrollment " + javaFirst.getId()
                        + " is COMPLETED, only an ACTIVE enrollment can change status"));
        assertThat(statusOf(javaFirst)).isEqualTo(EnrollmentStatus.COMPLETED);
    }

    @Test
    void completingACancelledOrCompletedEnrollmentGives409AndKeepsTheStatus() throws Exception {
        // Arrange
        javaFirst.setStatus(EnrollmentStatus.CANCELLED);
        enrollmentRepository.save(javaFirst);

        // Act + Assert
        mockMvc.perform(as(auth.teacherToken(), patch("/api/teaching/enrollments/" + javaFirst.getId() + "/complete")))
                .andExpect(status().isConflict());
        mockMvc.perform(as(auth.teacherToken(), patch("/api/teaching/enrollments/" + javaSecond.getId() + "/complete")))
                .andExpect(status().isConflict());
        assertThat(statusOf(javaFirst)).isEqualTo(EnrollmentStatus.CANCELLED);
        assertThat(statusOf(javaSecond)).isEqualTo(EnrollmentStatus.COMPLETED);
    }

    @Test
    void completingAnEnrollmentInAnotherTeachersCourseOrAMissingOneGives404AndChangesNothing() throws Exception {
        // Act + Assert
        mockMvc.perform(as(auth.teacherToken(), patch("/api/teaching/enrollments/" + foreignOne.getId() + "/complete")))
                .andExpect(status().isNotFound());
        mockMvc.perform(as(auth.teacherToken(), patch("/api/teaching/enrollments/999999/complete")))
                .andExpect(status().isNotFound());
        mockMvc.perform(as(auth.teacherToken(), patch("/api/teaching/enrollments/abc/complete")))
                .andExpect(status().isBadRequest());
        assertThat(statusOf(foreignOne)).isEqualTo(EnrollmentStatus.ACTIVE);
    }

    @Test
    void completingFreesTheSeatBecauseOnlyActiveEnrollmentsTakeOne() throws Exception {
        // Arrange
        mockMvc.perform(get("/api/courses/" + javaCourse.getId())).andExpect(jsonPath("$.availableSeats").value(9));

        // Act
        mockMvc.perform(as(auth.teacherToken(), patch("/api/teaching/enrollments/" + javaFirst.getId() + "/complete")))
                .andExpect(status().isOk());

        // Assert
        mockMvc.perform(get("/api/courses/" + javaCourse.getId())).andExpect(jsonPath("$.availableSeats").value(10));
    }

    @Test
    void onlyATeacherMayUseTheTeachingRoutes() throws Exception {
        // Act + Assert
        mockMvc.perform(get("/api/teaching/enrollments")).andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/api/teaching/enrollments/" + javaFirst.getId() + "/complete"))
                .andExpect(status().isUnauthorized());
        for (String token : new String[] {auth.studentToken(), auth.adminToken()}) {
            mockMvc.perform(as(token, get("/api/teaching/enrollments"))).andExpect(status().isForbidden());
            mockMvc.perform(as(token, patch("/api/teaching/enrollments/" + javaFirst.getId() + "/complete")))
                    .andExpect(status().isForbidden());
        }
        assertThat(statusOf(javaFirst)).isEqualTo(EnrollmentStatus.ACTIVE);
    }
}

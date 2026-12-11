package ro.mycode.onlineschool.enrollments;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
class AdminEnrollmentIT {

    private final AuthSupport auth = new AuthSupport();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CourseRepository courseRepository;

    @Autowired
    private TeacherRepository teacherRepository;

    @Autowired
    private EnrollmentRepository enrollmentRepository;

    private Enrollment first;
    private Enrollment second;
    private Enrollment third;

    @BeforeEach
    void seed() {
        enrollmentRepository.deleteAll();
        courseRepository.deleteAll();
        teacherRepository.deleteAll();
        Teacher prof = teacherRepository.save(Teacher.builder().fullName("Prof Unu")
                .email(AuthSupport.TEACHER_EMAIL).build());
        Teacher prof2 = teacherRepository.save(Teacher.builder().fullName("Prof Doi")
                .email(AuthSupport.OTHER_TEACHER_EMAIL).build());
        Course java = course("Java F4", prof);
        Course foreign = course("Foreign F4", prof2);
        first = enrollment(java, "sub-1", EnrollmentStatus.ACTIVE);
        second = enrollment(foreign, "sub-2", EnrollmentStatus.COMPLETED);
        third = enrollment(foreign, "sub-3", EnrollmentStatus.CANCELLED);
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

    @Test
    void theAdminSeesEveryEnrollmentOfEveryTeacherNewestFirst() throws Exception {
        // Act + Assert
        mockMvc.perform(as(auth.adminToken(), get("/api/admin/enrollments")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.content[0].id").value(third.getId()))
                .andExpect(jsonPath("$.content[1].id").value(second.getId()))
                .andExpect(jsonPath("$.content[2].id").value(first.getId()));
    }

    @Test
    void theStatusFilterAndPagingApplyInTheDatabase() throws Exception {
        // Act + Assert
        mockMvc.perform(as(auth.adminToken(), get("/api/admin/enrollments").param("status", "COMPLETED")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(second.getId()))
                .andExpect(jsonPath("$.content[0].status").value("COMPLETED"));
        mockMvc.perform(as(auth.adminToken(), get("/api/admin/enrollments").param("size", "2").param("page", "1")))
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2));
    }

    @Test
    void invalidParametersGive400() throws Exception {
        // Act + Assert
        mockMvc.perform(as(auth.adminToken(), get("/api/admin/enrollments").param("status", "DONE")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(as(auth.adminToken(), get("/api/admin/enrollments").param("size", "0")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void onlyTheAdminMayListAllEnrollments() throws Exception {
        // Act + Assert
        mockMvc.perform(get("/api/admin/enrollments")).andExpect(status().isUnauthorized());
        mockMvc.perform(as(auth.teacherToken(), get("/api/admin/enrollments"))).andExpect(status().isForbidden());
        mockMvc.perform(as(auth.studentToken(), get("/api/admin/enrollments"))).andExpect(status().isForbidden());
    }
}

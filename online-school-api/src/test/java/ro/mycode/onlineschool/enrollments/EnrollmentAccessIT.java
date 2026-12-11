package ro.mycode.onlineschool.enrollments;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
import ro.mycode.onlineschool.enrollments.model.Enrollment;
import ro.mycode.onlineschool.enrollments.model.EnrollmentStatus;
import ro.mycode.onlineschool.enrollments.repository.EnrollmentRepository;
import ro.mycode.onlineschool.support.AuthSupport;
import ro.mycode.onlineschool.teachers.model.Teacher;
import ro.mycode.onlineschool.teachers.repository.TeacherRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Access matrix for the F4 routes (contract "Cine ce poate" + "Inscrieri"): anonymous, every role, the owner
 * and another user of the same role. Every 401/403/404 also checks that the database did not change.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class EnrollmentAccessIT {

    private final AuthSupport auth = new AuthSupport();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CourseRepository courseRepository;

    @Autowired
    private TeacherRepository teacherRepository;

    @Autowired
    private EnrollmentRepository enrollmentRepository;

    private Course mine;
    private Course foreign;
    private Enrollment studentEnrollment;
    private Enrollment otherStudentEnrollment;

    @BeforeEach
    void seed() {
        enrollmentRepository.deleteAll();
        courseRepository.deleteAll();
        teacherRepository.deleteAll();
        Teacher prof = teacherRepository.save(Teacher.builder().fullName("Prof Unu")
                .email(AuthSupport.TEACHER_EMAIL).build());
        Teacher prof2 = teacherRepository.save(Teacher.builder().fullName("Prof Doi")
                .email(AuthSupport.OTHER_TEACHER_EMAIL).build());
        mine = course("Mine F4", prof);
        foreign = course("Foreign F4", prof2);
        String studentSub = subOf(auth.studentToken());
        String otherSub = subOf(auth.otherStudentToken());
        studentEnrollment = enrollment(mine, studentSub, AuthSupport.STUDENT_EMAIL);
        otherStudentEnrollment = enrollment(foreign, otherSub, AuthSupport.OTHER_STUDENT_EMAIL);
    }

    private String subOf(String token) {
        String payload = token.split("\\.")[1];
        byte[] json = java.util.Base64.getUrlDecoder().decode(payload);
        return objectMapper.readTree(new String(json, java.nio.charset.StandardCharsets.UTF_8)).get("sub").asText();
    }

    private Course course(String title, Teacher teacher) {
        return courseRepository.save(Course.builder().title(title).description("d")
                .price(new BigDecimal("100.00")).capacity(10).teacher(teacher).build());
    }

    private Enrollment enrollment(Course course, String studentId, String email) {
        return enrollmentRepository.save(Enrollment.builder().studentId(studentId).studentEmail(email)
                .studentName(email).course(course).status(EnrollmentStatus.ACTIVE)
                .pricePaid(course.getPrice()).build());
    }

    private MockHttpServletRequestBuilder as(String token, MockHttpServletRequestBuilder request) {
        return request.header(HttpHeaders.AUTHORIZATION, AuthSupport.bearer(token));
    }

    private EnrollmentStatus statusOf(Enrollment enrollment) {
        return enrollmentRepository.findById(enrollment.getId()).orElseThrow().getStatus();
    }

    private String enrollBody(Course course) {
        return "{\"courseId\": " + course.getId() + "}";
    }

    @Test
    void anonymousCallersGet401ProblemJsonOnEverySevenRoutesAndNothingChanges() throws Exception {
        // Act + Assert
        long before = enrollmentRepository.count();
        MockHttpServletRequestBuilder[] requests = {
                post("/api/enrollments").contentType(MediaType.APPLICATION_JSON).content(enrollBody(mine)),
                get("/api/enrollments"),
                get("/api/enrollments/" + studentEnrollment.getId()),
                patch("/api/enrollments/" + studentEnrollment.getId() + "/cancel"),
                get("/api/teaching/enrollments"),
                patch("/api/teaching/enrollments/" + studentEnrollment.getId() + "/complete"),
                get("/api/admin/enrollments")};
        for (MockHttpServletRequestBuilder request : requests) {
            mockMvc.perform(request)
                    .andExpect(status().isUnauthorized())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.status").value(401));
        }
        assertThat(enrollmentRepository.count()).isEqualTo(before);
        assertThat(statusOf(studentEnrollment)).isEqualTo(EnrollmentStatus.ACTIVE);
    }

    @Test
    void getOneEnrollment_ownerGets200_otherRolesGet403_otherStudentAndMissingGet404() throws Exception {
        // Act + Assert
        String url = "/api/enrollments/" + studentEnrollment.getId();
        mockMvc.perform(as(auth.studentToken(), get(url)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(studentEnrollment.getId()))
                .andExpect(jsonPath("$.studentEmail").value(AuthSupport.STUDENT_EMAIL))
                .andExpect(jsonPath("$.courseId").value(mine.getId()));
        mockMvc.perform(as(auth.adminToken(), get(url)))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        mockMvc.perform(as(auth.teacherToken(), get(url))).andExpect(status().isForbidden());
        mockMvc.perform(as(auth.otherStudentToken(), get(url))).andExpect(status().isNotFound());
        mockMvc.perform(as(auth.studentToken(), get("/api/enrollments/" + otherStudentEnrollment.getId())))
                .andExpect(status().isNotFound());
        mockMvc.perform(as(auth.studentToken(), get("/api/enrollments/999999"))).andExpect(status().isNotFound());
    }

    @Test
    void listMine_studentsSeeOnlyTheirOwn_otherRolesGet403() throws Exception {
        // Act + Assert
        mockMvc.perform(as(auth.studentToken(), get("/api/enrollments")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(studentEnrollment.getId()));
        mockMvc.perform(as(auth.otherStudentToken(), get("/api/enrollments")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(otherStudentEnrollment.getId()));
        mockMvc.perform(as(auth.teacherToken(), get("/api/enrollments"))).andExpect(status().isForbidden());
        mockMvc.perform(as(auth.adminToken(), get("/api/enrollments"))).andExpect(status().isForbidden());
    }

    @Test
    void createEnrollment_teacherAndAdminGet403AndNothingIsCreated() throws Exception {
        // Act + Assert
        long before = enrollmentRepository.count();
        for (String token : new String[] {auth.teacherToken(), auth.adminToken()}) {
            mockMvc.perform(as(token, post("/api/enrollments")).contentType(MediaType.APPLICATION_JSON)
                            .content(enrollBody(mine)))
                    .andExpect(status().isForbidden());
        }
        assertThat(enrollmentRepository.count()).isEqualTo(before);
        mockMvc.perform(as(auth.studentToken(), get("/api/courses/" + mine.getId())))
                .andExpect(jsonPath("$.availableSeats").value(9));
    }

    @Test
    void cancel_ownerGets200_otherRolesGet403_otherStudentAndMissingGet404_andStateStaysActiveOtherwise()
            throws Exception {
        // Act + Assert
        String url = "/api/enrollments/" + studentEnrollment.getId() + "/cancel";
        mockMvc.perform(as(auth.adminToken(), patch(url))).andExpect(status().isForbidden());
        mockMvc.perform(as(auth.teacherToken(), patch(url))).andExpect(status().isForbidden());
        mockMvc.perform(as(auth.otherStudentToken(), patch(url))).andExpect(status().isNotFound());
        mockMvc.perform(as(auth.studentToken(), patch("/api/enrollments/999999/cancel")))
                .andExpect(status().isNotFound());
        assertThat(statusOf(studentEnrollment)).isEqualTo(EnrollmentStatus.ACTIVE);
        assertThat(statusOf(otherStudentEnrollment)).isEqualTo(EnrollmentStatus.ACTIVE);

        mockMvc.perform(as(auth.studentToken(), patch(url)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        assertThat(statusOf(studentEnrollment)).isEqualTo(EnrollmentStatus.CANCELLED);
        assertThat(statusOf(otherStudentEnrollment)).isEqualTo(EnrollmentStatus.ACTIVE);
    }

    @Test
    void teachingList_eachTeacherSeesOnlyHisCourses_aTeacherWithoutProfileSeesNothing_otherRolesGet403()
            throws Exception {
        // Act + Assert
        mockMvc.perform(as(auth.teacherToken(), get("/api/teaching/enrollments")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(studentEnrollment.getId()));
        mockMvc.perform(as(auth.otherTeacherToken(), get("/api/teaching/enrollments")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(otherStudentEnrollment.getId()));
        mockMvc.perform(as(auth.thirdTeacherToken(), get("/api/teaching/enrollments")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.content.length()").value(0));
        mockMvc.perform(as(auth.studentToken(), get("/api/teaching/enrollments"))).andExpect(status().isForbidden());
        mockMvc.perform(as(auth.adminToken(), get("/api/teaching/enrollments"))).andExpect(status().isForbidden());
    }

    @Test
    void complete_onlyTheTeacherOfTheCourseSucceeds_otherTeachersGet404_otherRolesGet403_andStateIsKept()
            throws Exception {
        // Act + Assert
        String url = "/api/teaching/enrollments/" + studentEnrollment.getId() + "/complete";
        mockMvc.perform(as(auth.studentToken(), patch(url))).andExpect(status().isForbidden());
        mockMvc.perform(as(auth.adminToken(), patch(url))).andExpect(status().isForbidden());
        mockMvc.perform(as(auth.otherTeacherToken(), patch(url))).andExpect(status().isNotFound());
        mockMvc.perform(as(auth.thirdTeacherToken(), patch(url))).andExpect(status().isNotFound());
        mockMvc.perform(as(auth.teacherToken(), patch("/api/teaching/enrollments/999999/complete")))
                .andExpect(status().isNotFound());
        assertThat(statusOf(studentEnrollment)).isEqualTo(EnrollmentStatus.ACTIVE);

        mockMvc.perform(as(auth.teacherToken(), patch(url)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));
        assertThat(statusOf(studentEnrollment)).isEqualTo(EnrollmentStatus.COMPLETED);
        assertThat(statusOf(otherStudentEnrollment)).isEqualTo(EnrollmentStatus.ACTIVE);
    }

    @Test
    void adminList_onlyTheAdminSees200WithEveryEnrollment_otherRolesGet403() throws Exception {
        // Act + Assert
        mockMvc.perform(as(auth.adminToken(), get("/api/admin/enrollments")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2));
        mockMvc.perform(as(auth.teacherToken(), get("/api/admin/enrollments"))).andExpect(status().isForbidden());
        mockMvc.perform(as(auth.otherTeacherToken(), get("/api/admin/enrollments")))
                .andExpect(status().isForbidden());
        mockMvc.perform(as(auth.studentToken(), get("/api/admin/enrollments"))).andExpect(status().isForbidden());
        mockMvc.perform(as(auth.otherStudentToken(), get("/api/admin/enrollments")))
                .andExpect(status().isForbidden());
    }

    @Test
    void theEnrollmentBodyHasExactlyTheContractFields() throws Exception {
        // Act
        String body = mockMvc.perform(as(auth.studentToken(), get("/api/enrollments/" + studentEnrollment.getId())))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        // Assert
        JsonNode json = objectMapper.readTree(body);
        java.util.List<String> fields = new java.util.ArrayList<>();
        json.propertyNames().forEach(fields::add);
        assertThat(fields).containsExactlyInAnyOrder("id", "status", "pricePaid", "createdAt", "studentEmail",
                "studentName", "courseId", "courseTitle");
        assertThat(foreign.getId()).isNotEqualTo(mine.getId());
    }
}

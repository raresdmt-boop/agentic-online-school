package ro.mycode.onlineschool.enrollments;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import ro.mycode.onlineschool.TestcontainersConfiguration;
import ro.mycode.onlineschool.courses.model.Course;
import ro.mycode.onlineschool.courses.repository.CourseRepository;
import ro.mycode.onlineschool.enrollments.model.EnrollmentStatus;
import ro.mycode.onlineschool.enrollments.repository.EnrollmentRepository;
import ro.mycode.onlineschool.support.AuthSupport;
import ro.mycode.onlineschool.teachers.model.Teacher;
import ro.mycode.onlineschool.teachers.repository.TeacherRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class EnrollmentIT {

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

    private Teacher prof;
    private String student;
    private String otherStudent;

    @BeforeEach
    void seed() {
        enrollmentRepository.deleteAll();
        courseRepository.deleteAll();
        teacherRepository.deleteAll();
        prof = teacherRepository.save(Teacher.builder().fullName("Prof Unu").email(AuthSupport.TEACHER_EMAIL).build());
        student = auth.studentToken();
        otherStudent = auth.otherStudentToken();
    }

    private Course course(String title, int capacity, String price) {
        return courseRepository.save(Course.builder().title(title).description("d")
                .price(new BigDecimal(price)).capacity(capacity).teacher(prof).build());
    }

    private MockHttpServletRequestBuilder enrollAs(String token, Object courseId) {
        MockHttpServletRequestBuilder request = post("/api/enrollments")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"courseId\": " + courseId + "}");
        return token == null ? request : request.header(HttpHeaders.AUTHORIZATION, AuthSupport.bearer(token));
    }

    private MockHttpServletRequestBuilder as(String token, MockHttpServletRequestBuilder request) {
        return request.header(HttpHeaders.AUTHORIZATION, AuthSupport.bearer(token));
    }

    private long enroll(String token, Course course) throws Exception {
        MvcResult result = mockMvc.perform(enrollAs(token, course.getId())).andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private long active(Course course) {
        return enrollmentRepository.countByCourseIdAndStatus(course.getId(), EnrollmentStatus.ACTIVE);
    }

    @Test
    void studentEnrollsAndGets201WithLocationPriceAndTheStudentFromTheToken() throws Exception {
        // Arrange
        Course java = course("Java F4", 5, "100.00");

        // Act
        MvcResult result = mockMvc.perform(enrollAs(student, java.getId()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.pricePaid").value(100.00))
                .andExpect(jsonPath("$.studentEmail").value(AuthSupport.STUDENT_EMAIL))
                .andExpect(jsonPath("$.studentName").isNotEmpty())
                .andExpect(jsonPath("$.courseId").value(java.getId()))
                .andExpect(jsonPath("$.courseTitle").value("Java F4"))
                .andReturn();

        // Assert
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        assertThat(result.getResponse().getHeader("Location")).isEqualTo("/api/enrollments/" + body.get("id").asLong());
        assertThat(active(java)).isEqualTo(1);
        mockMvc.perform(get("/api/courses/" + java.getId()))
                .andExpect(jsonPath("$.availableSeats").value(4))
                .andExpect(jsonPath("$.capacity").value(5));
    }

    @Test
    void enrollingTwiceInTheSameCourseGives409AndKeepsOneEnrollment() throws Exception {
        // Arrange
        Course java = course("Java F4", 5, "100.00");
        enroll(student, java);

        // Act + Assert
        mockMvc.perform(enrollAs(student, java.getId()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("You already have an active enrollment in course 'Java F4'"));
        assertThat(enrollmentRepository.count()).isEqualTo(1);
    }

    @Test
    void aFullCourseGives409AndNoSecondEnrollment() throws Exception {
        // Arrange
        Course java = course("Java F4", 1, "100.00");
        enroll(student, java);

        // Act + Assert
        mockMvc.perform(enrollAs(otherStudent, java.getId()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Course 'Java F4' is full"));
        assertThat(enrollmentRepository.count()).isEqualTo(1);
    }

    @Test
    void cancellingFreesTheSeatAndTheOtherStudentCanEnroll() throws Exception {
        // Arrange
        Course java = course("Java F4", 1, "100.00");
        long first = enroll(student, java);

        // Act
        mockMvc.perform(as(student, patch("/api/enrollments/" + first + "/cancel")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        long second = enroll(otherStudent, java);

        // Assert
        assertThat(second).isNotEqualTo(first);
        mockMvc.perform(get("/api/courses/" + java.getId())).andExpect(jsonPath("$.availableSeats").value(0));
    }

    @Test
    void aStudentCanEnrollAgainAfterCancelling() throws Exception {
        // Arrange
        Course java = course("Java F4", 3, "100.00");
        long first = enroll(student, java);
        mockMvc.perform(as(student, patch("/api/enrollments/" + first + "/cancel"))).andExpect(status().isOk());

        // Act
        long again = enroll(student, java);

        // Assert
        assertThat(again).isNotEqualTo(first);
        assertThat(enrollmentRepository.count()).isEqualTo(2);
        assertThat(active(java)).isEqualTo(1);
    }

    @Test
    void thePriceStaysTheOneFromTheMomentOfEnrollmentAfterTheCoursePriceChanges() throws Exception {
        // Arrange
        Course java = course("Java F4", 5, "100.00");
        long id = enroll(student, java);

        // Act
        mockMvc.perform(as(auth.adminToken(), put("/api/courses/" + java.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Java F4\",\"description\":\"d\",\"price\":250,\"capacity\":5,"
                                + "\"teacherId\":" + prof.getId() + "}"))
                .andExpect(status().isOk());

        // Assert
        mockMvc.perform(as(student, get("/api/enrollments/" + id)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pricePaid").value(100.00));
    }

    @Test
    void enrollingInAMissingCourseGives404() throws Exception {
        // Act + Assert
        mockMvc.perform(enrollAs(student, 999999))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Course with id 999999 was not found"));
        assertThat(enrollmentRepository.count()).isZero();
    }

    @Test
    void invalidBodiesGive400AndCreateNothing() throws Exception {
        // Act + Assert
        mockMvc.perform(as(student, post("/api/enrollments")).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.courseId").value("must not be null"));
        mockMvc.perform(enrollAs(student, "\"abc\"")).andExpect(status().isBadRequest());
        assertThat(enrollmentRepository.count()).isZero();
    }

    @Test
    void myEnrollmentsAreOnlyMineNewestFirstAndAnotherStudentsIdIs404() throws Exception {
        // Arrange
        Course java = course("Java F4", 5, "100.00");
        Course spring = course("Spring F4", 5, "150.00");
        long first = enroll(student, java);
        long second = enroll(student, spring);
        long foreign = enroll(otherStudent, java);

        // Act + Assert
        mockMvc.perform(as(student, get("/api/enrollments")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(second))
                .andExpect(jsonPath("$[1].id").value(first));
        mockMvc.perform(as(student, get("/api/enrollments/" + foreign))).andExpect(status().isNotFound());
        mockMvc.perform(as(student, get("/api/enrollments/abc"))).andExpect(status().isBadRequest());
        mockMvc.perform(as(otherStudent, get("/api/enrollments/" + first))).andExpect(status().isNotFound());
    }

    @Test
    void cancellingSomeoneElsesEnrollmentGives404AndKeepsItActive() throws Exception {
        // Arrange
        Course java = course("Java F4", 5, "100.00");
        long foreign = enroll(otherStudent, java);

        // Act + Assert
        mockMvc.perform(as(student, patch("/api/enrollments/" + foreign + "/cancel")))
                .andExpect(status().isNotFound());
        assertThat(enrollmentRepository.findById(foreign).orElseThrow().getStatus())
                .isEqualTo(EnrollmentStatus.ACTIVE);
    }

    @Test
    void cancellingTwiceGives409TheSecondTime() throws Exception {
        // Arrange
        Course java = course("Java F4", 5, "100.00");
        long id = enroll(student, java);
        mockMvc.perform(as(student, patch("/api/enrollments/" + id + "/cancel"))).andExpect(status().isOk());

        // Act + Assert
        mockMvc.perform(as(student, patch("/api/enrollments/" + id + "/cancel")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail")
                        .value("Enrollment " + id + " is CANCELLED, only an ACTIVE enrollment can change status"));
        assertThat(enrollmentRepository.findById(id).orElseThrow().getStatus())
                .isEqualTo(EnrollmentStatus.CANCELLED);
    }

    @Test
    void cancellingACompletedEnrollmentGives409AndKeepsItCompleted() throws Exception {
        // Arrange
        Course java = course("Java F4", 5, "100.00");
        long id = enroll(student, java);
        var enrollment = enrollmentRepository.findById(id).orElseThrow();
        enrollment.setStatus(EnrollmentStatus.COMPLETED);
        enrollmentRepository.save(enrollment);

        // Act + Assert
        mockMvc.perform(as(student, patch("/api/enrollments/" + id + "/cancel")))
                .andExpect(status().isConflict());
        assertThat(enrollmentRepository.findById(id).orElseThrow().getStatus())
                .isEqualTo(EnrollmentStatus.COMPLETED);
    }

    @Test
    void onlyAStudentMayEnrollOrReadMine() throws Exception {
        // Arrange
        Course java = course("Java F4", 5, "100.00");

        // Act + Assert
        mockMvc.perform(enrollAs(null, java.getId())).andExpect(status().isUnauthorized());
        mockMvc.perform(enrollAs(auth.adminToken(), java.getId())).andExpect(status().isForbidden());
        mockMvc.perform(enrollAs(auth.teacherToken(), java.getId())).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/enrollments")).andExpect(status().isUnauthorized());
        mockMvc.perform(as(auth.adminToken(), get("/api/enrollments"))).andExpect(status().isForbidden());
        mockMvc.perform(as(auth.teacherToken(), get("/api/enrollments/1"))).andExpect(status().isForbidden());
        mockMvc.perform(as(auth.teacherToken(), patch("/api/enrollments/1/cancel"))).andExpect(status().isForbidden());
        assertThat(enrollmentRepository.count()).isZero();
    }

    @Test
    void twoParallelRequestsForTheLastSeatGiveOneCreatedAndOneConflict() throws Exception {
        // Arrange
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            for (int round = 0; round < 5; round++) {
                Course lastSeat = course("Last seat " + round, 1, "100.00");
                CountDownLatch ready = new CountDownLatch(2);
                CountDownLatch go = new CountDownLatch(1);
                List<Future<Integer>> results = new ArrayList<>();
                for (String token : List.of(student, otherStudent)) {
                    Callable<Integer> request = () -> {
                        ready.countDown();
                        go.await();
                        return mockMvc.perform(enrollAs(token, lastSeat.getId())).andReturn().getResponse().getStatus();
                    };
                    results.add(executor.submit(request));
                }

                // Act
                ready.await(10, TimeUnit.SECONDS);
                go.countDown();
                List<Integer> statuses = new ArrayList<>();
                for (Future<Integer> result : results) {
                    statuses.add(result.get(30, TimeUnit.SECONDS));
                }

                // Assert
                assertThat(statuses).containsExactlyInAnyOrder(201, 409);
                assertThat(active(lastSeat)).isEqualTo(1);
                assertThat(enrollmentRepository.count()).isEqualTo(round + 1);
            }
        } finally {
            executor.shutdownNow();
        }
    }
    @Test
    void deletingACourseWithEnrollmentsGives409AndKeepsTheCourse() throws Exception {
        // Arrange
        Course java = course("Java F4", 5, "100.00");
        enroll(student, java);

        // Act + Assert
        mockMvc.perform(as(auth.adminToken(), org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .delete("/api/courses/" + java.getId())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail")
                        .value("Course with id " + java.getId() + " has enrollments and cannot be deleted"));
        assertThat(courseRepository.existsById(java.getId())).isTrue();
    }

    @Test
    void shrinkingTheCapacityBelowTheActiveEnrollmentsGives409AndKeepsTheCapacity() throws Exception {
        // Arrange
        Course java = course("Java F4", 3, "100.00");
        enroll(student, java);
        enroll(otherStudent, java);

        // Act + Assert
        mockMvc.perform(updateCapacity(java, 1))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Capacity 1 is below the 2 active enrollments of the course"));
        assertThat(courseRepository.findById(java.getId()).orElseThrow().getCapacity()).isEqualTo(3);
        mockMvc.perform(updateCapacity(java, 2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableSeats").value(0));
    }

    private MockHttpServletRequestBuilder updateCapacity(Course course, int capacity) {
        return as(auth.adminToken(), put("/api/courses/" + course.getId()))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"" + course.getTitle() + "\",\"description\":\"d\",\"price\":100,\"capacity\":"
                        + capacity + ",\"teacherId\":" + prof.getId() + "}");
    }
}

package ro.mycode.onlineschool.enrollments;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import ro.mycode.onlineschool.TestcontainersConfiguration;
import ro.mycode.onlineschool.courses.model.Course;
import ro.mycode.onlineschool.courses.repository.CourseRepository;
import ro.mycode.onlineschool.enrollments.model.EnrollmentStatus;
import ro.mycode.onlineschool.enrollments.repository.EnrollmentRepository;
import ro.mycode.onlineschool.support.AuthSupport;
import ro.mycode.onlineschool.teachers.model.Teacher;
import ro.mycode.onlineschool.teachers.repository.TeacherRepository;
import tools.jackson.databind.ObjectMapper;

/**
 * Parallel requests on the same enrollment or the same student/course pair (rule: the state transition and the
 * "already enrolled" check must hold under concurrency, not only in sequence).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class EnrollmentStateRaceIT {

    private static final int ROUNDS = 5;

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
    private String teacher;

    @BeforeEach
    void seed() {
        enrollmentRepository.deleteAll();
        courseRepository.deleteAll();
        teacherRepository.deleteAll();
        prof = teacherRepository.save(Teacher.builder().fullName("Prof Unu").email(AuthSupport.TEACHER_EMAIL).build());
        student = auth.studentToken();
        teacher = auth.teacherToken();
    }

    private Course course(String title, int capacity) {
        return courseRepository.save(Course.builder().title(title).description("d")
                .price(new BigDecimal("100.00")).capacity(capacity).teacher(prof).build());
    }

    private MockHttpServletRequestBuilder as(String token, MockHttpServletRequestBuilder request) {
        return request.header(HttpHeaders.AUTHORIZATION, AuthSupport.bearer(token));
    }

    private long enroll(String token, Course course) throws Exception {
        String body = mockMvc.perform(as(token, post("/api/enrollments")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"courseId\": " + course.getId() + "}"))
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
    }

    private List<Integer> parallel(List<Callable<Integer>> calls) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(calls.size());
        try {
            CountDownLatch ready = new CountDownLatch(calls.size());
            CountDownLatch go = new CountDownLatch(1);
            List<Future<Integer>> futures = new ArrayList<>();
            for (Callable<Integer> call : calls) {
                futures.add(executor.submit(() -> {
                    ready.countDown();
                    go.await();
                    return call.call();
                }));
            }
            ready.await(10, TimeUnit.SECONDS);
            go.countDown();
            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> future : futures) {
                statuses.add(future.get(30, TimeUnit.SECONDS));
            }
            return statuses;
        } finally {
            executor.shutdownNow();
        }
    }

    private Callable<Integer> patchAs(String token, String url) {
        return () -> mockMvc.perform(as(token, patch(url))).andReturn().getResponse().getStatus();
    }

    @Test
    void theSameStudentEnrollingTwiceInParallelGetsOneCreatedAndOneConflictAndOneActiveRow() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            // Arrange
            Course java = course("Twice " + round, 5);
            Callable<Integer> request = () -> mockMvc.perform(as(student, post("/api/enrollments"))
                            .contentType(MediaType.APPLICATION_JSON).content("{\"courseId\": " + java.getId() + "}"))
                    .andReturn().getResponse().getStatus();

            // Act
            List<Integer> statuses = parallel(List.of(request, request));

            // Assert
            assertThat(statuses).containsExactlyInAnyOrder(201, 409);
            assertThat(enrollmentRepository.countByCourseIdAndStatus(java.getId(), EnrollmentStatus.ACTIVE))
                    .isEqualTo(1);
        }
    }

    @Test
    void twoParallelCancelsOfTheSameEnrollmentGiveOneOkAndOneConflict() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            // Arrange
            long id = enroll(student, course("Cancel " + round, 5));
            Callable<Integer> cancel = patchAs(student, "/api/enrollments/" + id + "/cancel");

            // Act
            List<Integer> statuses = parallel(List.of(cancel, cancel));

            // Assert
            assertThat(statuses).containsExactlyInAnyOrder(200, 409);
            assertThat(enrollmentRepository.findById(id).orElseThrow().getStatus())
                    .isEqualTo(EnrollmentStatus.CANCELLED);
        }
    }

    @Test
    void twoParallelCompletesOfTheSameEnrollmentGiveOneOkAndOneConflict() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            // Arrange
            long id = enroll(student, course("Complete " + round, 5));
            Callable<Integer> complete = patchAs(teacher, "/api/teaching/enrollments/" + id + "/complete");

            // Act
            List<Integer> statuses = parallel(List.of(complete, complete));

            // Assert
            assertThat(statuses).containsExactlyInAnyOrder(200, 409);
            assertThat(enrollmentRepository.findById(id).orElseThrow().getStatus())
                    .isEqualTo(EnrollmentStatus.COMPLETED);
        }
    }

    @Test
    void aCancelAndACompleteInParallelOnTheSameEnrollmentLeaveExactlyOneTransition() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            // Arrange
            long id = enroll(student, course("Race " + round, 5));
            Callable<Integer> cancel = patchAs(student, "/api/enrollments/" + id + "/cancel");
            Callable<Integer> complete = patchAs(teacher, "/api/teaching/enrollments/" + id + "/complete");

            // Act
            List<Integer> statuses = parallel(List.of(cancel, complete));

            // Assert
            assertThat(statuses).containsExactlyInAnyOrder(200, 409);
            EnrollmentStatus finalStatus = enrollmentRepository.findById(id).orElseThrow().getStatus();
            int cancelStatus = statuses.get(0);
            assertThat(finalStatus).isEqualTo(cancelStatus == 200 ? EnrollmentStatus.CANCELLED
                    : EnrollmentStatus.COMPLETED);
        }
    }
}

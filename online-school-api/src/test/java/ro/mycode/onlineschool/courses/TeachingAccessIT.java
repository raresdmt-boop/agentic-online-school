package ro.mycode.onlineschool.courses;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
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
import ro.mycode.onlineschool.support.KeycloakTestContainer;
import ro.mycode.onlineschool.teachers.model.Teacher;
import ro.mycode.onlineschool.teachers.repository.TeacherRepository;

/**
 * F3b access matrix derived from the contract (openapi.yaml, api-contract.md) and FEATURES.md F3b:
 * route x caller -> status, plus the database state after every refused request.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class TeachingAccessIT {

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
    private Course profJava;
    private Course profSpring;
    private Course prof3Kotlin;

    @BeforeEach
    void seed() {
        enrollmentRepository.deleteAll();
        courseRepository.deleteAll();
        teacherRepository.deleteAll();
        prof = teacherRepository.save(Teacher.builder().fullName("Prof Unu").email(AuthSupport.TEACHER_EMAIL).build());
        prof3 = teacherRepository.save(Teacher.builder().fullName("Prof Trei").email(AuthSupport.THIRD_TEACHER_EMAIL).build());
        profJava = saveCourse("Java Basics", "100.00", 5, prof);
        profSpring = saveCourse("Spring Boot", "300.00", 5, prof);
        prof3Kotlin = saveCourse("Kotlin", "200.00", 5, prof3);
    }

    // ---------- PUT /api/courses/{id}: 403 leaves the database untouched ----------

    @ParameterizedTest(name = "{0}")
    @MethodSource("refusedUpdates")
    void teacherUpdateRefusedWith403ProblemJsonAndChangesNothing(String label, String email, String course,
            String teacherOfBody) throws Exception {
        // Arrange
        List<String> before = snapshot();

        // Act + Assert
        mockMvc.perform(update(auth.token(email, AuthSupport.PASSWORD), courseId(course), "Hijacked", teacherId(teacherOfBody)))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.title").value("Forbidden"));
        assertThat(snapshot()).isEqualTo(before);
    }

    static Stream<Arguments> refusedUpdates() {
        return Stream.of(
                Arguments.of("prof on the course of prof3", AuthSupport.TEACHER_EMAIL, "prof3Kotlin", "prof3"),
                Arguments.of("prof on the course of prof3, body names prof", AuthSupport.TEACHER_EMAIL,
                        "prof3Kotlin", "prof"),
                Arguments.of("prof moving own course to prof3", AuthSupport.TEACHER_EMAIL, "profJava", "prof3"),
                Arguments.of("prof3 on the course of prof", AuthSupport.THIRD_TEACHER_EMAIL, "profJava", "prof"),
                Arguments.of("prof3 taking over the course of prof", AuthSupport.THIRD_TEACHER_EMAIL, "profJava", "prof3"),
                Arguments.of("teacher without a record on a course", AuthSupport.OTHER_TEACHER_EMAIL, "profJava", "prof"));
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {AuthSupport.STUDENT_EMAIL, AuthSupport.OTHER_STUDENT_EMAIL})
    void studentUpdateRefusedWith403AndChangesNothing(String email) throws Exception {
        // Arrange
        List<String> before = snapshot();

        // Act + Assert
        mockMvc.perform(update(auth.token(email, AuthSupport.PASSWORD), profJava.getId(), "By Student", prof.getId()))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        assertThat(snapshot()).isEqualTo(before);
    }

    @Test
    void anonymousUpdateGets401ProblemJsonAndChangesNothing() throws Exception {
        // Arrange
        List<String> before = snapshot();

        // Act + Assert
        mockMvc.perform(put("/api/courses/" + profJava.getId()).contentType(MediaType.APPLICATION_JSON)
                        .content(body("Anon", prof.getId())))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401));
        assertThat(snapshot()).isEqualTo(before);
    }

    // ---------- PUT /api/courses/{id}: 404 for a missing course comes before 403 ----------

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {AuthSupport.TEACHER_EMAIL, AuthSupport.THIRD_TEACHER_EMAIL,
            AuthSupport.OTHER_TEACHER_EMAIL, AuthSupport.ADMIN_EMAIL})
    void missingCourseAnswers404ProblemJsonForEveryWriterAndChangesNothing(String email) throws Exception {
        // Arrange
        List<String> before = snapshot();

        // Act + Assert (the body even names a teacher the caller may not assign)
        mockMvc.perform(update(auth.token(email, AuthSupport.PASSWORD), 999999L, "Ghost", prof3.getId()))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(404));
        assertThat(snapshot()).isEqualTo(before);
        assertThat(courseRepository.findById(999999L)).isEmpty();
    }

    // ---------- PUT /api/courses/{id}: 409 and 400 for a teacher leave the database untouched ----------

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"Kotlin", "Spring Boot"})
    void teacherUpdateWithATitleOfAnotherCourseGets409ProblemJsonAndChangesNothing(String takenTitle) throws Exception {
        // Arrange (Kotlin belongs to prof3, Spring Boot is another course of prof)
        List<String> before = snapshot();

        // Act + Assert
        mockMvc.perform(update(auth.teacherToken(), profJava.getId(), takenTitle, prof.getId()))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.detail").value("Course with title '" + takenTitle + "' already exists"));
        assertThat(snapshot()).isEqualTo(before);
    }

    @Test
    void teacherKeepingTheOwnTitleIsNotAConflict() throws Exception {
        // Act + Assert
        mockMvc.perform(update(auth.teacherToken(), profJava.getId(), "Java Basics", prof.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Java Basics"));
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {
            "{}",
            "{\"title\":\"  \",\"description\":\"d\",\"price\":100,\"capacity\":5,\"teacherId\":%d}",
            "{\"title\":\"T\",\"description\":\"d\",\"price\":-1,\"capacity\":5,\"teacherId\":%d}",
            "{\"title\":\"T\",\"description\":\"d\",\"price\":100,\"capacity\":0,\"teacherId\":%d}",
            "{\"title\":\"T\",\"description\":\"d\",\"price\":100,\"capacity\":5}",
            "{\"title\":\"T\",\"description\":\"d\",\"price\":100,\"capacity\":5,\"teacherId\":%d"})
    void teacherUpdateWithAnInvalidBodyGets400ProblemJsonAndChangesNothing(String template) throws Exception {
        // Arrange
        List<String> before = snapshot();
        String json = template.contains("%d") ? template.formatted(prof.getId()) : template;

        // Act + Assert
        mockMvc.perform(put("/api/courses/" + profJava.getId())
                        .header(HttpHeaders.AUTHORIZATION, AuthSupport.bearer(auth.teacherToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400));
        assertThat(snapshot()).isEqualTo(before);
    }

    @Test
    void teacherUpdateWithANonNumericIdGets400ProblemJsonAndChangesNothing() throws Exception {
        // Arrange
        List<String> before = snapshot();

        // Act + Assert
        mockMvc.perform(put("/api/courses/abc")
                        .header(HttpHeaders.AUTHORIZATION, AuthSupport.bearer(auth.teacherToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("Whatever", prof.getId())))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400));
        assertThat(snapshot()).isEqualTo(before);
    }

    // ---------- PUT /api/courses/{id}: success ----------

    @Test
    void teacherUpdatesOwnCourseAndEveryFieldIsStored() throws Exception {
        // Act
        mockMvc.perform(put("/api/courses/" + profJava.getId())
                        .header(HttpHeaders.AUTHORIZATION, AuthSupport.bearer(auth.teacherToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Java Advanced\",\"description\":\"new d\",\"price\":250.50,"
                                + "\"capacity\":9,\"teacherId\":" + prof.getId() + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(profJava.getId()))
                .andExpect(jsonPath("$.title").value("Java Advanced"))
                .andExpect(jsonPath("$.capacity").value(9))
                .andExpect(jsonPath("$.teacher.id").value(prof.getId()));

        // Assert
        Course stored = courseRepository.findById(profJava.getId()).orElseThrow();
        assertThat(stored.getTitle()).isEqualTo("Java Advanced");
        assertThat(stored.getDescription()).isEqualTo("new d");
        assertThat(stored.getPrice()).isEqualByComparingTo("250.50");
        assertThat(stored.getCapacity()).isEqualTo(9);
        assertThat(stored.getTeacher().getId()).isEqualTo(prof.getId());
        assertThat(courseRepository.findById(profSpring.getId()).orElseThrow().getTitle()).isEqualTo("Spring Boot");
        assertThat(courseRepository.findById(prof3Kotlin.getId()).orElseThrow().getTitle()).isEqualTo("Kotlin");
    }

    @Test
    void adminUpdatesAnyCourseAndMayChangeItsTeacher() throws Exception {
        // Act
        mockMvc.perform(update(auth.adminToken(), profJava.getId(), "Moved By Admin", prof3.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.teacher.id").value(prof3.getId()));

        // Assert
        Course stored = courseRepository.findById(profJava.getId()).orElseThrow();
        assertThat(stored.getTitle()).isEqualTo("Moved By Admin");
        assertThat(stored.getTeacher().getId()).isEqualTo(prof3.getId());
    }

    // ---------- GET /api/teaching/courses ----------

    @Test
    void anonymousAndForgedTokenGet401ProblemJson() throws Exception {
        // Act + Assert
        mockMvc.perform(get("/api/teaching/courses"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401));
        mockMvc.perform(get("/api/teaching/courses").header(HttpHeaders.AUTHORIZATION, "Bearer not-a-jwt"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        mockMvc.perform(get("/api/teaching/courses").header(HttpHeaders.AUTHORIZATION,
                        AuthSupport.bearer(forgedToken(KeycloakTestContainer.issuerUri()))))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {AuthSupport.STUDENT_EMAIL, AuthSupport.OTHER_STUDENT_EMAIL, AuthSupport.ADMIN_EMAIL})
    void rolesWithoutCourseWriteOwnGet403ProblemJsonAndNothingIsLinked(String email) throws Exception {
        // Arrange
        List<String> before = snapshot();

        // Act + Assert
        mockMvc.perform(mine(auth.token(email, AuthSupport.PASSWORD)))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.title").value("Forbidden"));
        assertThat(snapshot()).isEqualTo(before);
        assertThat(teacherRepository.findAll()).allMatch(t -> t.getAccountId() == null);
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"size=0", "size=51", "size=-1", "size=abc", "page=-1", "page=abc", "sort=bogus",
            "direction=sideways"})
    void invalidParametersGet400ProblemJson(String query) throws Exception {
        // Arrange
        String[] pair = query.split("=");

        // Act + Assert
        mockMvc.perform(mine(auth.teacherToken()).param(pair[0], pair[1]))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void sizeAtTheContractMaximumIsAccepted() throws Exception {
        // Act + Assert
        mockMvc.perform(mine(auth.teacherToken()).param("size", "50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(50))
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    void defaultsAreFirstPageOf12SortedByTitleAscendingWithTheContractShape() throws Exception {
        // Act + Assert
        mockMvc.perform(mine(auth.teacherToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(12))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.content[0].id").value(profJava.getId()))
                .andExpect(jsonPath("$.content[0].title").value("Java Basics"))
                .andExpect(jsonPath("$.content[0].capacity").value(5))
                .andExpect(jsonPath("$.content[0].availableSeats").value(5))
                .andExpect(jsonPath("$.content[0].createdAt").isNotEmpty())
                .andExpect(jsonPath("$.content[0].teacher.id").value(prof.getId()))
                .andExpect(jsonPath("$.content[0].teacher.email").value(AuthSupport.TEACHER_EMAIL))
                .andExpect(jsonPath("$.content[1].title").value("Spring Boot"));
    }

    @Test
    void sortByPriceAndSecondPageStayWithinTheOwnCourses() throws Exception {
        // Act + Assert (prof3 course costs 200, between the two courses of prof)
        mockMvc.perform(mine(auth.teacherToken()).param("sort", "price").param("direction", "desc")
                        .param("size", "1").param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Java Basics"));
    }

    @Test
    void teacherIdInTheQueryIsIgnoredForEveryValue() throws Exception {
        // Act + Assert
        for (Long other : List.of(prof3.getId(), prof.getId(), 999999L)) {
            mockMvc.perform(mine(auth.teacherToken()).param("teacherId", other.toString()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalElements").value(2))
                    .andExpect(jsonPath("$.content[?(@.teacher.id != " + prof.getId() + ")]").isEmpty());
        }
    }

    @Test
    void searchWithoutAMatchGivesAnEmptyPageAndNeverReachesOtherTeachersCourses() throws Exception {
        // Act + Assert ("Kotlin" belongs to prof3)
        mockMvc.perform(mine(auth.teacherToken()).param("search", "kotlin"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.content.length()").value(0));
    }

    @Test
    void teacherWithARecordAndNoCoursesGets200WithAnEmptyPage() throws Exception {
        // Arrange
        courseRepository.delete(prof3Kotlin);

        // Act + Assert
        mockMvc.perform(mine(auth.thirdTeacherToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.content.length()").value(0));
    }

    @Test
    void teacherWithoutARecordGetsAnEmptyPageEvenWhenAskingForAnotherTeachersId() throws Exception {
        // Arrange (prof2 has no Teacher record)
        List<String> before = snapshot();

        // Act + Assert
        mockMvc.perform(mine(auth.otherTeacherToken()).param("teacherId", prof.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.content.length()").value(0));
        assertThat(snapshot()).isEqualTo(before);
        assertThat(teacherRepository.findAll()).allMatch(t -> t.getAccountId() == null);
    }

    // ---------- GET /api/users/me never links the record ----------

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {AuthSupport.TEACHER_EMAIL, AuthSupport.OTHER_TEACHER_EMAIL, AuthSupport.THIRD_TEACHER_EMAIL,
            AuthSupport.ADMIN_EMAIL, AuthSupport.STUDENT_EMAIL})
    void usersMeLinksNoTeacherRecordForAnyRole(String email) throws Exception {
        // Arrange (a record for prof2 too, so every teacher caller has one that could be linked)
        teacherRepository.save(Teacher.builder().fullName("Prof Doi").email(AuthSupport.OTHER_TEACHER_EMAIL).build());
        List<String> before = snapshot();

        // Act
        mockMvc.perform(get("/api/users/me")
                        .header(HttpHeaders.AUTHORIZATION, AuthSupport.bearer(auth.token(email, AuthSupport.PASSWORD))))
                .andExpect(status().isOk());

        // Assert
        assertThat(teacherRepository.findAll()).hasSize(3).allMatch(t -> t.getAccountId() == null);
        assertThat(snapshot()).isEqualTo(before);
    }

    // ---------- helpers ----------

    private MockHttpServletRequestBuilder mine(String token) {
        return get("/api/teaching/courses").header(HttpHeaders.AUTHORIZATION, AuthSupport.bearer(token));
    }

    private MockHttpServletRequestBuilder update(String token, Long courseId, String title, Long teacherId) {
        return put("/api/courses/" + courseId)
                .header(HttpHeaders.AUTHORIZATION, AuthSupport.bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body(title, teacherId));
    }

    private static String body(String title, Long teacherId) {
        return "{\"title\":\"%s\",\"description\":\"d\",\"price\":100,\"capacity\":5,\"teacherId\":%d}"
                .formatted(title, teacherId);
    }

    private Long courseId(String key) {
        return switch (key) {
            case "profJava" -> profJava.getId();
            case "profSpring" -> profSpring.getId();
            case "prof3Kotlin" -> prof3Kotlin.getId();
            default -> throw new IllegalArgumentException(key);
        };
    }

    private Long teacherId(String key) {
        return switch (key) {
            case "prof" -> prof.getId();
            case "prof3" -> prof3.getId();
            default -> throw new IllegalArgumentException(key);
        };
    }

    /** Everything a refused request must not touch; the account link is left out on purpose. */
    private List<String> snapshot() {
        Stream<String> courses = courseRepository.findAll().stream()
                .sorted(Comparator.comparing(Course::getId))
                .map(c -> "course|%d|%s|%s|%s|%d|%d".formatted(c.getId(), c.getTitle(), c.getDescription(),
                        c.getPrice().toPlainString(), c.getCapacity(), c.getTeacher().getId()));
        Stream<String> teachers = teacherRepository.findAll().stream()
                .sorted(Comparator.comparing(Teacher::getId))
                .map(t -> "teacher|%d|%s|%s".formatted(t.getId(), t.getFullName(), t.getEmail()));
        return Stream.concat(courses, teachers).toList();
    }

    private Course saveCourse(String title, String price, int capacity, Teacher teacher) {
        return courseRepository.save(Course.builder().title(title).description("d")
                .price(new BigDecimal(price)).capacity(capacity).teacher(teacher).build());
    }

    /** The only hand-made JWT: structurally valid, signed with a key the API does not trust. */
    private static String forgedToken(String issuer) {
        try {
            java.security.KeyPairGenerator generator = java.security.KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            java.security.KeyPair pair = generator.generateKeyPair();
            String header = b64("{\"alg\":\"RS256\",\"typ\":\"JWT\"}");
            String payload = b64("{\"iss\":\"%s\",\"sub\":\"forged\",\"exp\":%d,\"realm_access\":{\"roles\":[\"TEACHER\"]}}"
                    .formatted(issuer, (new Date().getTime() + 300_000) / 1000));
            java.security.Signature signature = java.security.Signature.getInstance("SHA256withRSA");
            signature.initSign(pair.getPrivate());
            signature.update((header + "." + payload).getBytes(StandardCharsets.US_ASCII));
            return header + "." + payload + "."
                    + Base64.getUrlEncoder().withoutPadding().encodeToString(signature.sign());
        } catch (java.security.GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String b64(String json) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(json.getBytes(StandardCharsets.UTF_8));
    }
}

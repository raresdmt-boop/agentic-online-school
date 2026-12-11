package ro.mycode.onlineschool.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.math.BigDecimal;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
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

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class SecurityIT {

    private static final Map<String, String> TOKENS = new ConcurrentHashMap<>();

    private enum Write {
        COURSE_POST, COURSE_PUT, COURSE_DELETE, TEACHER_POST, TEACHER_PUT, TEACHER_DELETE
    }

    private record State(List<String> courses, List<String> teachers) {
    }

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
    private Course springBoot;

    @BeforeEach
    void seedDatabase() {
        enrollmentRepository.deleteAll();
        courseRepository.deleteAll();
        teacherRepository.deleteAll();
        ana = teacherRepository.save(Teacher.builder().fullName("Ana Pop").email("ana@school.test").build());
        springBoot = courseRepository.save(Course.builder()
                .title("Spring Boot")
                .description("REST APIs")
                .price(new BigDecimal("150.00"))
                .capacity(5)
                .teacher(ana)
                .build());
    }

    // ---------- 401: no token, invalid token, token signed with another key ----------

    @ParameterizedTest
    @EnumSource(Write.class)
    void writesReturn401ProblemJsonWithoutTokenAndChangeNothing(Write write) throws Exception {
        // Arrange
        State before = snapshot();

        // Act + Assert
        mockMvc.perform(request(write))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.title").value("Unauthorized"))
                .andExpect(jsonPath("$.detail").isNotEmpty());
        assertThat(snapshot()).isEqualTo(before);
    }

    @ParameterizedTest
    @EnumSource(Write.class)
    void writesReturn401ForTokenSignedWithAnotherKeyAndChangeNothing(Write write) throws Exception {
        // Arrange
        State before = snapshot();
        String forged = forgedToken(KeycloakTestContainer.issuerUri(), 300_000);

        // Act + Assert
        mockMvc.perform(request(write).header(HttpHeaders.AUTHORIZATION, AuthSupport.bearer(forged)))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401));
        assertThat(snapshot()).isEqualTo(before);
    }

    @ParameterizedTest
    @MethodSource("publicRoutes")
    void publicRoutesReturn401ForGarbageToken(String path) throws Exception {
        // Act + Assert
        mockMvc.perform(get(resolve(path)).header(HttpHeaders.AUTHORIZATION, "Bearer not-a-jwt"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401));
    }

    @ParameterizedTest
    @MethodSource("publicRoutes")
    void publicRoutesReturn401ForTokenSignedWithAnotherKey(String path) throws Exception {
        // Arrange
        String forged = forgedToken(KeycloakTestContainer.issuerUri(), 300_000);

        // Act + Assert
        mockMvc.perform(get(resolve(path)).header(HttpHeaders.AUTHORIZATION, AuthSupport.bearer(forged)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @ParameterizedTest
    @MethodSource("publicRoutes")
    void publicRoutesReturn401ForExpiredToken(String path) throws Exception {
        // Arrange (a real token cannot be made to expire inside a test: the expired token is signed with
        // another key, so this case proves only that an expired token is never accepted)
        String expired = forgedToken(KeycloakTestContainer.issuerUri(), -3_600_000);

        // Act + Assert
        mockMvc.perform(get(resolve(path)).header(HttpHeaders.AUTHORIZATION, AuthSupport.bearer(expired)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void usersMeReturns401ForGarbageAndForeignTokens() throws Exception {
        // Act + Assert
        mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer not-a-jwt"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
        mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION,
                        AuthSupport.bearer(forgedToken(KeycloakTestContainer.issuerUri(), 300_000))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    // ---------- 403: valid token, role without the authority ----------

    @ParameterizedTest(name = "{0} as {1}")
    @MethodSource("forbiddenCallers")
    void writesReturn403ProblemJsonForRolesWithoutTheAuthorityAndChangeNothing(Write write, String email)
            throws Exception {
        // Arrange
        State before = snapshot();

        // Act + Assert
        mockMvc.perform(request(write).header(HttpHeaders.AUTHORIZATION, bearerFor(email)))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.title").value("Forbidden"))
                .andExpect(jsonPath("$.detail").isNotEmpty());
        assertThat(snapshot()).isEqualTo(before);
    }

    // ---------- success: ADMIN ----------

    @Test
    void adminCreatesCourseAndGets201() throws Exception {
        // Act
        mockMvc.perform(request(Write.COURSE_POST).header(HttpHeaders.AUTHORIZATION, bearerFor(AuthSupport.ADMIN_EMAIL)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("New Course"));

        // Assert
        assertThat(courseRepository.count()).isEqualTo(2);
    }

    @Test
    void adminUpdatesCourseAndGets200() throws Exception {
        // Act
        mockMvc.perform(request(Write.COURSE_PUT).header(HttpHeaders.AUTHORIZATION, bearerFor(AuthSupport.ADMIN_EMAIL)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Renamed Course"));

        // Assert
        assertThat(courseRepository.findById(springBoot.getId()).orElseThrow().getTitle()).isEqualTo("Renamed Course");
    }

    @Test
    void adminDeletesCourseAndGets204() throws Exception {
        // Act
        mockMvc.perform(request(Write.COURSE_DELETE).header(HttpHeaders.AUTHORIZATION, bearerFor(AuthSupport.ADMIN_EMAIL)))
                .andExpect(status().isNoContent());

        // Assert
        assertThat(courseRepository.existsById(springBoot.getId())).isFalse();
    }

    @Test
    void adminCreatesTeacherAndGets201() throws Exception {
        // Act
        mockMvc.perform(request(Write.TEACHER_POST).header(HttpHeaders.AUTHORIZATION, bearerFor(AuthSupport.ADMIN_EMAIL)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("dan@school.test"));

        // Assert
        assertThat(teacherRepository.count()).isEqualTo(2);
    }

    @Test
    void adminUpdatesTeacherAndGets200() throws Exception {
        // Act
        mockMvc.perform(request(Write.TEACHER_PUT).header(HttpHeaders.AUTHORIZATION, bearerFor(AuthSupport.ADMIN_EMAIL)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Ana Changed"));

        // Assert
        assertThat(teacherRepository.findById(ana.getId()).orElseThrow().getFullName()).isEqualTo("Ana Changed");
    }

    @Test
    void adminDeletesTeacherWithoutCoursesAndGets204() throws Exception {
        // Arrange
        enrollmentRepository.deleteAll();
        courseRepository.deleteAll();

        // Act
        mockMvc.perform(request(Write.TEACHER_DELETE).header(HttpHeaders.AUTHORIZATION, bearerFor(AuthSupport.ADMIN_EMAIL)))
                .andExpect(status().isNoContent());

        // Assert
        assertThat(teacherRepository.existsById(ana.getId())).isFalse();
    }

    // ---------- public routes ----------

    @ParameterizedTest
    @MethodSource("publicRoutes")
    void publicRoutesReturn200WithoutToken(String path) throws Exception {
        // Act + Assert (the paths use ids that exist in the seeded database)
        mockMvc.perform(get(resolve(path)))
                .andExpect(status().isOk());
    }

    @ParameterizedTest
    @MethodSource("publicRoutes")
    void publicRoutesReturn200WithAnyValidRoleToken(String path) throws Exception {
        // Act + Assert
        mockMvc.perform(get(resolve(path)).header(HttpHeaders.AUTHORIZATION, bearerFor(AuthSupport.STUDENT_EMAIL)))
                .andExpect(status().isOk());
    }

    @Test
    void swaggerAndApiDocsAndHealthStayPublic() throws Exception {
        // Act + Assert
        mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
        mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    // ---------- GET /api/users/me ----------

    @Test
    void usersMeReturns401ProblemJsonWithoutToken() throws Exception {
        // Act + Assert
        mockMvc.perform(get("/api/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.title").value("Unauthorized"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("meCallers")
    void usersMeReturnsTheTokenUserWithRolesAndAuthorities(String email, String fullName, String role,
            List<String> authorities) throws Exception {
        // Arrange
        String token = tokenFor(email);
        String sub = SignedJWT.parse(token).getJWTClaimsSet().getSubject();

        // Act + Assert
        mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, AuthSupport.bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(sub))
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.fullName").value(fullName))
                .andExpect(jsonPath("$.roles").value(Matchers.contains(role)))
                .andExpect(jsonPath("$.authorities").value(Matchers.containsInAnyOrder(authorities.toArray())));
    }

    // ---------- removed route ----------

    @Test
    void registerRouteDoesNotExist() throws Exception {
        // Act + Assert
        mockMvc.perform(post("/api/auth/register").header(HttpHeaders.AUTHORIZATION, bearerFor(AuthSupport.ADMIN_EMAIL))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void registerRouteReturns404WithoutToken() throws Exception {
        // Act + Assert
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void openingRegisterDoesNotExtendToOtherMethodsOrAuthPaths() throws Exception {
        // Act + Assert (only POST on the exact path reaches routing; the rest stay protected)
        mockMvc.perform(get("/api/auth/register"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    // ---------- data ----------

    static Stream<String> publicRoutes() {
        return Stream.of("/api/courses", "/api/courses/{course}", "/api/teachers", "/api/teachers/{teacher}");
    }

    static Stream<Arguments> forbiddenCallers() {
        List<String> callers = List.of(AuthSupport.STUDENT_EMAIL, AuthSupport.OTHER_STUDENT_EMAIL,
                AuthSupport.TEACHER_EMAIL, AuthSupport.OTHER_TEACHER_EMAIL);
        return Stream.of(Write.values())
                .flatMap(write -> callers.stream()
                        .filter(email -> write != Write.COURSE_PUT || !email.startsWith("prof"))
                        .map(email -> Arguments.of(write, email)));
    }

    static Stream<Arguments> meCallers() {
        List<String> student = List.of("ENROLLMENT_CREATE", "ENROLLMENT_READ_OWN");
        List<String> teacher = List.of("COURSE_WRITE_OWN", "ENROLLMENT_READ_TEACHING", "ENROLLMENT_COMPLETE_TEACHING");
        List<String> admin = List.of("COURSE_WRITE", "TEACHER_WRITE", "ENROLLMENT_READ_ALL");
        return Stream.of(
                Arguments.of(AuthSupport.ADMIN_EMAIL, "Admin School", "ADMIN", admin),
                Arguments.of(AuthSupport.TEACHER_EMAIL, "Prof Unu", "TEACHER", teacher),
                Arguments.of(AuthSupport.OTHER_TEACHER_EMAIL, "Prof Doi", "TEACHER", teacher),
                Arguments.of(AuthSupport.STUDENT_EMAIL, "Student Unu", "STUDENT", student),
                Arguments.of(AuthSupport.OTHER_STUDENT_EMAIL, "Student Doi", "STUDENT", student));
    }

    // ---------- helpers ----------

    private String resolve(String path) {
        return path.replace("{course}", springBoot.getId().toString()).replace("{teacher}", ana.getId().toString());
    }

    private MockHttpServletRequestBuilder request(Write write) {
        String json = MediaType.APPLICATION_JSON_VALUE;
        return switch (write) {
            case COURSE_POST -> post("/api/courses").contentType(json).content(courseJson("New Course"));
            case COURSE_PUT -> put("/api/courses/" + springBoot.getId())
                    .contentType(json).content(courseJson("Renamed Course"));
            case COURSE_DELETE -> delete("/api/courses/" + springBoot.getId());
            case TEACHER_POST -> post("/api/teachers").contentType(json)
                    .content("{\"fullName\": \"Dan Ilie\", \"email\": \"dan@school.test\"}");
            case TEACHER_PUT -> put("/api/teachers/" + ana.getId()).contentType(json)
                    .content("{\"fullName\": \"Ana Changed\", \"email\": \"ana@school.test\"}");
            case TEACHER_DELETE -> delete("/api/teachers/" + ana.getId());
        };
    }

    private String courseJson(String title) {
        return "{\"title\": \"%s\", \"description\": \"d\", \"price\": 100, \"capacity\": 5, \"teacherId\": %d}"
                .formatted(title, ana.getId());
    }

    private State snapshot() {
        List<String> courses = courseRepository.findAll().stream()
                .map(c -> "%d|%s|%s|%s|%d|%d".formatted(c.getId(), c.getTitle(), c.getDescription(),
                        c.getPrice().toPlainString(), c.getCapacity(), c.getTeacher().getId()))
                .sorted()
                .toList();
        List<String> teachers = teacherRepository.findAll().stream()
                .map(t -> "%d|%s|%s".formatted(t.getId(), t.getFullName(), t.getEmail()))
                .sorted()
                .toList();
        return new State(courses, teachers);
    }

    private String tokenFor(String email) {
        return TOKENS.computeIfAbsent(email, e -> auth.token(e, AuthSupport.PASSWORD));
    }

    private String bearerFor(String email) {
        return AuthSupport.bearer(tokenFor(email));
    }

    private static String forgedToken(String issuer, long expiresInMillis) throws Exception {
        RSAKey strangerKey = new RSAKeyGenerator(2048).keyID("stranger").generate();
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer(issuer)
                .subject("sub-forged")
                .claim("email", "forged@example.com")
                .claim("name", "Forged")
                .claim("realm_access", Map.of("roles", List.of("ADMIN")))
                .expirationTime(new Date(System.currentTimeMillis() + expiresInMillis))
                .build();
        SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("stranger").build(), claims);
        jwt.sign(new RSASSASigner(strangerKey));
        return jwt.serialize();
    }
}

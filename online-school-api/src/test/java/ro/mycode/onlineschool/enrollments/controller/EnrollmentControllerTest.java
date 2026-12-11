package ro.mycode.onlineschool.enrollments.controller;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import ro.mycode.onlineschool.courses.exceptions.CourseNotFoundException;
import ro.mycode.onlineschool.enrollments.EnrollmentFixtures;
import ro.mycode.onlineschool.enrollments.exceptions.AlreadyEnrolledException;
import ro.mycode.onlineschool.enrollments.exceptions.CourseFullException;
import ro.mycode.onlineschool.enrollments.exceptions.EnrollmentNotActiveException;
import ro.mycode.onlineschool.enrollments.exceptions.EnrollmentNotFoundException;
import ro.mycode.onlineschool.enrollments.model.EnrollmentStatus;
import ro.mycode.onlineschool.enrollments.service.EnrollmentCommandService;
import ro.mycode.onlineschool.enrollments.service.EnrollmentQueryService;

@AutoConfigureMockMvc(addFilters = false)
@WebMvcTest(EnrollmentController.class)
class EnrollmentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private EnrollmentCommandService enrollmentCommandService;

    @MockitoBean
    private EnrollmentQueryService enrollmentQueryService;

    private static JwtAuthenticationToken student() {
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "none").subject("sub-student")
                .claim("email", "student@school.test").claim("name", "Student One").build();
        return new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority("ENROLLMENT_CREATE"),
                new SimpleGrantedAuthority("ENROLLMENT_READ_OWN")));
    }

    @Test
    void enrollReturns201WithLocationAndTheEnrollment() throws Exception {
        // Arrange
        when(enrollmentCommandService.enroll(EnrollmentFixtures.STUDENT, 1L))
                .thenReturn(EnrollmentFixtures.response(7L, EnrollmentStatus.ACTIVE));

        // Act + Assert
        mockMvc.perform(post("/api/enrollments").principal(student())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"courseId\": 1}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/enrollments/7"))
                .andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.pricePaid").value(100.00))
                .andExpect(jsonPath("$.courseId").value(1))
                .andExpect(jsonPath("$.courseTitle").value("Java F1"))
                .andExpect(jsonPath("$.studentEmail").value("student@school.test"));
    }

    @Test
    void enrollReturns404ForAMissingCourse() throws Exception {
        // Arrange
        when(enrollmentCommandService.enroll(EnrollmentFixtures.STUDENT, 99L))
                .thenThrow(new CourseNotFoundException(99L));

        // Act + Assert
        mockMvc.perform(post("/api/enrollments").principal(student())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"courseId\": 99}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Course with id 99 was not found"))
                .andExpect(jsonPath("$.instance").value("/api/enrollments"));
    }

    @Test
    void enrollReturns409WhenTheCourseIsFull() throws Exception {
        // Arrange
        when(enrollmentCommandService.enroll(EnrollmentFixtures.STUDENT, 1L))
                .thenThrow(new CourseFullException("Java F1"));

        // Act + Assert
        mockMvc.perform(post("/api/enrollments").principal(student())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"courseId\": 1}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Course 'Java F1' is full"))
                .andExpect(jsonPath("$.instance").value("/api/enrollments"));
    }

    @Test
    void enrollReturns409WhenAlreadyEnrolled() throws Exception {
        // Arrange
        when(enrollmentCommandService.enroll(EnrollmentFixtures.STUDENT, 1L))
                .thenThrow(new AlreadyEnrolledException("Java F1"));

        // Act + Assert
        mockMvc.perform(post("/api/enrollments").principal(student())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"courseId\": 1}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("You already have an active enrollment in course 'Java F1'"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"courseId\": null}"})
    void enrollReturns400WithErrorsWhenCourseIdIsMissing(String body) throws Exception {
        // Act + Assert
        mockMvc.perform(post("/api/enrollments").principal(student())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.courseId").value("must not be null"));
        verifyNoInteractions(enrollmentCommandService);
    }

    @Test
    void enrollReturns400ForANonNumericCourseId() throws Exception {
        // Act + Assert
        mockMvc.perform(post("/api/enrollments").principal(student())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"courseId\": \"abc\"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(enrollmentCommandService);
    }

    @Test
    void enrollReturns400ForAnUnreadableBody() throws Exception {
        // Act + Assert
        mockMvc.perform(post("/api/enrollments").principal(student())
                        .contentType(MediaType.APPLICATION_JSON).content("not json"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(enrollmentCommandService);
    }

    @Test
    void findMineReturnsTheListNewestFirstAsReturnedByTheService() throws Exception {
        // Arrange
        when(enrollmentQueryService.findMine(EnrollmentFixtures.STUDENT)).thenReturn(List.of(
                EnrollmentFixtures.response(9L, EnrollmentStatus.ACTIVE),
                EnrollmentFixtures.response(3L, EnrollmentStatus.CANCELLED)));

        // Act + Assert
        mockMvc.perform(get("/api/enrollments").principal(student()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(9))
                .andExpect(jsonPath("$[1].status").value("CANCELLED"));
    }

    @Test
    void findMineReturnsAnEmptyArrayWithoutEnrollments() throws Exception {
        // Arrange
        when(enrollmentQueryService.findMine(EnrollmentFixtures.STUDENT)).thenReturn(List.of());

        // Act + Assert
        mockMvc.perform(get("/api/enrollments").principal(student()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void findMineByIdReturns200() throws Exception {
        // Arrange
        when(enrollmentQueryService.findMineById(EnrollmentFixtures.STUDENT, 7L))
                .thenReturn(EnrollmentFixtures.response(7L, EnrollmentStatus.ACTIVE));

        // Act + Assert
        mockMvc.perform(get("/api/enrollments/7").principal(student()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(7));
    }

    @Test
    void findMineByIdReturns404WhenItIsNotTheStudents() throws Exception {
        // Arrange
        when(enrollmentQueryService.findMineById(EnrollmentFixtures.STUDENT, 7L))
                .thenThrow(new EnrollmentNotFoundException(7L));

        // Act + Assert
        mockMvc.perform(get("/api/enrollments/7").principal(student()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Enrollment with id 7 was not found"))
                .andExpect(jsonPath("$.instance").value("/api/enrollments/7"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/enrollments/abc"})
    void findMineByIdReturns400ForANonNumericId(String path) throws Exception {
        // Act + Assert
        mockMvc.perform(get(path).principal(student()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.id").value("Invalid value 'abc'"));
        verifyNoInteractions(enrollmentQueryService);
    }

    @Test
    void cancelReturns200WithTheCancelledEnrollment() throws Exception {
        // Arrange
        when(enrollmentCommandService.cancel(EnrollmentFixtures.STUDENT, 7L))
                .thenReturn(EnrollmentFixtures.response(7L, EnrollmentStatus.CANCELLED));

        // Act + Assert
        mockMvc.perform(patch("/api/enrollments/7/cancel").principal(student()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        verify(enrollmentCommandService).cancel(eq(EnrollmentFixtures.STUDENT), eq(7L));
    }

    @Test
    void cancelReturns404WhenItIsNotTheStudents() throws Exception {
        // Arrange
        when(enrollmentCommandService.cancel(EnrollmentFixtures.STUDENT, 7L))
                .thenThrow(new EnrollmentNotFoundException(7L));

        // Act + Assert
        mockMvc.perform(patch("/api/enrollments/7/cancel").principal(student()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Enrollment with id 7 was not found"));
    }

    @Test
    void cancelReturns409WhenTheEnrollmentIsNotActive() throws Exception {
        // Arrange
        when(enrollmentCommandService.cancel(EnrollmentFixtures.STUDENT, 7L))
                .thenThrow(new EnrollmentNotActiveException(7L, EnrollmentStatus.COMPLETED));

        // Act + Assert
        mockMvc.perform(patch("/api/enrollments/7/cancel").principal(student()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail")
                        .value("Enrollment 7 is COMPLETED, only an ACTIVE enrollment can change status"))
                .andExpect(jsonPath("$.instance").value("/api/enrollments/7/cancel"));
    }

    @Test
    void cancelReturns400ForANonNumericId() throws Exception {
        // Act + Assert
        mockMvc.perform(patch("/api/enrollments/abc/cancel").principal(student()))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(enrollmentCommandService);
    }
}

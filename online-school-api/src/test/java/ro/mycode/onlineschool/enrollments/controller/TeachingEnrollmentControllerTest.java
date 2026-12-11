package ro.mycode.onlineschool.enrollments.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import ro.mycode.onlineschool.enrollments.EnrollmentFixtures;
import ro.mycode.onlineschool.enrollments.dto.TeachingEnrollmentSearchRequest;
import ro.mycode.onlineschool.enrollments.exceptions.EnrollmentNotActiveException;
import ro.mycode.onlineschool.enrollments.exceptions.EnrollmentNotFoundException;
import ro.mycode.onlineschool.enrollments.model.EnrollmentStatus;
import ro.mycode.onlineschool.enrollments.service.EnrollmentCommandService;
import ro.mycode.onlineschool.enrollments.service.EnrollmentQueryService;
import ro.mycode.onlineschool.system.PageResponse;
import ro.mycode.onlineschool.users.model.CurrentUser;

@AutoConfigureMockMvc(addFilters = false)
@WebMvcTest(TeachingEnrollmentController.class)
class TeachingEnrollmentControllerTest {

    private static final CurrentUser ANA = new CurrentUser("sub-ana", "ana@school.test", "Ana Pop");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private EnrollmentCommandService enrollmentCommandService;

    @MockitoBean
    private EnrollmentQueryService enrollmentQueryService;

    private static JwtAuthenticationToken teacher() {
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "none").subject("sub-ana")
                .claim("email", "ana@school.test").claim("name", "Ana Pop").build();
        return new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority("ENROLLMENT_READ_TEACHING"),
                new SimpleGrantedAuthority("ENROLLMENT_COMPLETE_TEACHING")));
    }

    @Test
    void searchReturns200WithDefaultsAndTheTokenUser() throws Exception {
        // Arrange
        when(enrollmentQueryService.searchTeaching(any(CurrentUser.class), any(TeachingEnrollmentSearchRequest.class)))
                .thenReturn(new PageResponse<>(List.of(EnrollmentFixtures.response(7L, EnrollmentStatus.ACTIVE)),
                        0, 12, 1, 1));

        // Act + Assert
        mockMvc.perform(get("/api/teaching/enrollments").principal(teacher()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(7))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.size").value(12));
        verify(enrollmentQueryService).searchTeaching(ANA, new TeachingEnrollmentSearchRequest(null, null, 0, 12));
    }

    @Test
    void searchPassesAllParametersToTheService() throws Exception {
        // Arrange
        when(enrollmentQueryService.searchTeaching(any(CurrentUser.class), any(TeachingEnrollmentSearchRequest.class)))
                .thenReturn(new PageResponse<>(List.of(), 2, 5, 0, 0));

        // Act + Assert
        mockMvc.perform(get("/api/teaching/enrollments").principal(teacher())
                        .param("courseId", "4").param("status", "COMPLETED").param("page", "2").param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0));
        verify(enrollmentQueryService).searchTeaching(ANA,
                new TeachingEnrollmentSearchRequest(4L, EnrollmentStatus.COMPLETED, 2, 5));
    }

    @ParameterizedTest
    @CsvSource({"page,-1", "page,abc", "size,0", "size,51", "size,abc", "courseId,abc", "status,DONE"})
    void searchReturns400ForInvalidParametersWithoutCallingTheService(String name, String value) throws Exception {
        // Act + Assert
        mockMvc.perform(get("/api/teaching/enrollments").principal(teacher()).param(name, value))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors." + name).exists());
        verifyNoInteractions(enrollmentQueryService);
    }

    @Test
    void completeReturns200WithTheCompletedEnrollment() throws Exception {
        // Arrange
        when(enrollmentCommandService.complete(ANA, 7L))
                .thenReturn(EnrollmentFixtures.response(7L, EnrollmentStatus.COMPLETED));

        // Act + Assert
        mockMvc.perform(patch("/api/teaching/enrollments/7/complete").principal(teacher()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));
    }

    @Test
    void completeReturns404WhenTheEnrollmentIsNotInACourseOfTheTeacher() throws Exception {
        // Arrange
        when(enrollmentCommandService.complete(ANA, 7L)).thenThrow(new EnrollmentNotFoundException(7L));

        // Act + Assert
        mockMvc.perform(patch("/api/teaching/enrollments/7/complete").principal(teacher()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Enrollment with id 7 was not found"))
                .andExpect(jsonPath("$.instance").value("/api/teaching/enrollments/7/complete"));
    }

    @Test
    void completeReturns409WhenTheEnrollmentIsNotActive() throws Exception {
        // Arrange
        when(enrollmentCommandService.complete(ANA, 7L))
                .thenThrow(new EnrollmentNotActiveException(7L, EnrollmentStatus.COMPLETED));

        // Act + Assert
        mockMvc.perform(patch("/api/teaching/enrollments/7/complete").principal(teacher()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail")
                        .value("Enrollment 7 is COMPLETED, only an ACTIVE enrollment can change status"));
    }

    @Test
    void completeReturns400ForANonNumericId() throws Exception {
        // Act + Assert
        mockMvc.perform(patch("/api/teaching/enrollments/abc/complete").principal(teacher()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.id").value("Invalid value 'abc'"));
        verifyNoInteractions(enrollmentCommandService);
    }
}

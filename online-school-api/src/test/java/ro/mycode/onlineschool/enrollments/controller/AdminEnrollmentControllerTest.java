package ro.mycode.onlineschool.enrollments.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import ro.mycode.onlineschool.enrollments.EnrollmentFixtures;
import ro.mycode.onlineschool.enrollments.dto.AdminEnrollmentSearchRequest;
import ro.mycode.onlineschool.enrollments.model.EnrollmentStatus;
import ro.mycode.onlineschool.enrollments.service.EnrollmentQueryService;
import ro.mycode.onlineschool.system.PageResponse;

@AutoConfigureMockMvc(addFilters = false)
@WebMvcTest(AdminEnrollmentController.class)
class AdminEnrollmentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private EnrollmentQueryService enrollmentQueryService;

    @Test
    void searchReturns200WithDefaults() throws Exception {
        // Arrange
        when(enrollmentQueryService.searchAll(any(AdminEnrollmentSearchRequest.class)))
                .thenReturn(new PageResponse<>(List.of(EnrollmentFixtures.response(7L, EnrollmentStatus.ACTIVE)),
                        0, 12, 1, 1));

        // Act + Assert
        mockMvc.perform(get("/api/admin/enrollments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(7))
                .andExpect(jsonPath("$.content[0].courseTitle").value("Java F1"));
        verify(enrollmentQueryService).searchAll(new AdminEnrollmentSearchRequest(null, 0, 12));
    }

    @Test
    void searchPassesTheStatusAndPaging() throws Exception {
        // Arrange
        when(enrollmentQueryService.searchAll(any(AdminEnrollmentSearchRequest.class)))
                .thenReturn(new PageResponse<>(List.of(), 1, 5, 0, 0));

        // Act + Assert
        mockMvc.perform(get("/api/admin/enrollments").param("status", "COMPLETED").param("page", "1")
                        .param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0));
        verify(enrollmentQueryService).searchAll(new AdminEnrollmentSearchRequest(EnrollmentStatus.COMPLETED, 1, 5));
    }

    @ParameterizedTest
    @CsvSource({"page,-1", "page,abc", "size,0", "size,51", "status,DONE"})
    void searchReturns400ForInvalidParametersWithoutCallingTheService(String name, String value) throws Exception {
        // Act + Assert
        mockMvc.perform(get("/api/admin/enrollments").param(name, value))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors." + name).exists());
        verifyNoInteractions(enrollmentQueryService);
    }
}

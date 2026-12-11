package ro.mycode.onlineschool.courses.controller;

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
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import ro.mycode.onlineschool.courses.CourseFixtures;
import ro.mycode.onlineschool.courses.dto.TeachingCourseSearchRequest;
import ro.mycode.onlineschool.courses.service.CourseQueryService;
import ro.mycode.onlineschool.system.PageResponse;
import ro.mycode.onlineschool.users.model.CurrentUser;

@AutoConfigureMockMvc(addFilters = false)
@WebMvcTest(TeachingCourseController.class)
class TeachingCourseControllerTest {

    private static final CurrentUser ANA = new CurrentUser("sub-ana", "ana@school.test", "Ana Pop");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CourseQueryService courseQueryService;

    private static JwtAuthenticationToken teacher() {
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "none").subject("sub-ana")
                .claim("email", "ana@school.test").claim("name", "Ana Pop").build();
        return new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority("COURSE_WRITE_OWN")));
    }

    @Test
    void searchMineReturns200WithDefaultsAndTheTokenUser() throws Exception {
        // Arrange
        when(courseQueryService.searchTeaching(any(CurrentUser.class), any(TeachingCourseSearchRequest.class)))
                .thenReturn(new PageResponse<>(List.of(CourseFixtures.javaResponse(1L)), 0, 12, 1, 1));

        // Act + Assert
        mockMvc.perform(get("/api/teaching/courses").principal(teacher()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value("Java F1"))
                .andExpect(jsonPath("$.totalElements").value(1));
        verify(courseQueryService).searchTeaching(ANA,
                new TeachingCourseSearchRequest(null, 0, 12, "title", "asc"));
    }

    @Test
    void searchMineReturnsAnEmptyPageAs200AndIgnoresTeacherId() throws Exception {
        // Arrange
        when(courseQueryService.searchTeaching(any(CurrentUser.class), any(TeachingCourseSearchRequest.class)))
                .thenReturn(new PageResponse<>(List.of(), 1, 5, 0, 0));

        // Act + Assert
        mockMvc.perform(get("/api/teaching/courses").principal(teacher())
                        .param("teacherId", "999").param("search", "java").param("page", "1").param("size", "5")
                        .param("sort", "price").param("direction", "desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0));
        verify(courseQueryService).searchTeaching(ANA,
                new TeachingCourseSearchRequest("java", 1, 5, "price", "desc"));
    }

    @ParameterizedTest
    @CsvSource({
            "page, -1",
            "page, abc",
            "size, 0",
            "size, 51",
            "sort, capacity",
            "direction, up"
    })
    void searchMineReturns400WhenParameterIsInvalid(String parameter, String value) throws Exception {
        // Act + Assert
        mockMvc.perform(get("/api/teaching/courses").principal(teacher()).param(parameter, value))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Request validation failed"))
                .andExpect(jsonPath("$.errors." + parameter).exists());
        verifyNoInteractions(courseQueryService);
    }
}

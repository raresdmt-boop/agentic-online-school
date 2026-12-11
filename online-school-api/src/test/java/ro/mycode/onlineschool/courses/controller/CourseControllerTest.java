package ro.mycode.onlineschool.courses.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import ro.mycode.onlineschool.courses.exceptions.CourseNotOwnedException;
import ro.mycode.onlineschool.courses.exceptions.CourseTeacherChangeNotAllowedException;
import ro.mycode.onlineschool.users.model.CurrentUser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import ro.mycode.onlineschool.courses.CourseFixtures;
import ro.mycode.onlineschool.courses.dto.CourseRequest;
import ro.mycode.onlineschool.courses.dto.CourseSearchRequest;
import ro.mycode.onlineschool.courses.exceptions.CourseAlreadyExistsException;
import ro.mycode.onlineschool.courses.exceptions.CourseCapacityBelowEnrollmentsException;
import ro.mycode.onlineschool.courses.exceptions.CourseHasEnrollmentsException;
import ro.mycode.onlineschool.courses.exceptions.CourseNotFoundException;
import ro.mycode.onlineschool.courses.service.CourseCommandService;
import ro.mycode.onlineschool.courses.service.CourseQueryService;
import ro.mycode.onlineschool.system.PageResponse;
import ro.mycode.onlineschool.teachers.exceptions.TeacherNotFoundException;

@AutoConfigureMockMvc(addFilters = false)
@WebMvcTest(CourseController.class)
class CourseControllerTest {

    private static final String COURSE_JSON = """
            {"title": "Java F1", "description": "Intro to Java", "price": 100, "capacity": 5, "teacherId": 1}
            """;

    private static final JwtAuthenticationToken ADMIN = token("sub-admin", "COURSE_WRITE");
    private static final JwtAuthenticationToken TEACHER = token("sub-ana", "COURSE_WRITE_OWN");

    @Autowired
    private MockMvc mockMvc;

    private static JwtAuthenticationToken token(String subject, String authority) {
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "none").subject(subject)
                .claim("email", subject + "@school.test").claim("name", subject).build();
        return new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority(authority)));
    }

    @MockitoBean
    private CourseQueryService courseQueryService;

    @MockitoBean
    private CourseCommandService courseCommandService;

    @Test
    void searchReturns200WithPageOfCourses() throws Exception {
        // Arrange
        when(courseQueryService.search(any(CourseSearchRequest.class)))
                .thenReturn(new PageResponse<>(List.of(CourseFixtures.javaResponse(1L)), 0, 12, 1, 1));

        // Act + Assert
        mockMvc.perform(get("/api/courses"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Java F1"))
                .andExpect(jsonPath("$.content[0].availableSeats").value(5))
                .andExpect(jsonPath("$.content[0].teacher.fullName").value("Ana Pop"))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(12))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1));
        verify(courseQueryService).search(new CourseSearchRequest(null, null, 0, 12, "title", "asc"));
    }

    @Test
    void searchPassesAllParametersToTheService() throws Exception {
        // Arrange
        when(courseQueryService.search(any(CourseSearchRequest.class)))
                .thenReturn(new PageResponse<>(List.of(), 2, 50, 0, 0));

        // Act + Assert
        mockMvc.perform(get("/api/courses")
                        .param("teacherId", "3")
                        .param("search", "java")
                        .param("page", "2")
                        .param("size", "50")
                        .param("sort", "createdAt")
                        .param("direction", "desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0));
        verify(courseQueryService).search(new CourseSearchRequest(3L, "java", 2, 50, "createdAt", "desc"));
    }

    @ParameterizedTest
    @CsvSource({
            "page, -1",
            "page, abc",
            "size, 0",
            "size, 51",
            "teacherId, abc",
            "sort, capacity",
            "direction, up"
    })
    void searchReturns400WhenParameterIsInvalid(String parameter, String value) throws Exception {
        // Act + Assert
        mockMvc.perform(get("/api/courses").param(parameter, value))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Request validation failed"))
                .andExpect(jsonPath("$.errors." + parameter).exists());
        verifyNoInteractions(courseQueryService);
    }

    @Test
    void createReturns404WhenTeacherIsMissing() throws Exception {
        // Arrange
        when(courseCommandService.create(any(CourseRequest.class)))
                .thenThrow(new TeacherNotFoundException(999999L));

        // Act + Assert
        mockMvc.perform(post("/api/courses").contentType(MediaType.APPLICATION_JSON).content(COURSE_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Teacher with id 999999 was not found"));
    }

    @Test
    void findByIdReturns200WhenCourseExists() throws Exception {
        // Arrange
        when(courseQueryService.findById(1L)).thenReturn(CourseFixtures.javaResponse(1L));

        // Act + Assert
        mockMvc.perform(get("/api/courses/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.price").value(100.00))
                .andExpect(jsonPath("$.capacity").value(5));
    }

    @Test
    void findByIdReturns404WhenCourseIsMissing() throws Exception {
        // Arrange
        when(courseQueryService.findById(999999L)).thenThrow(new CourseNotFoundException(999999L));

        // Act + Assert
        mockMvc.perform(get("/api/courses/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Course with id 999999 was not found"));
    }

    @Test
    void findByIdReturns400WhenIdIsNotNumeric() throws Exception {
        // Act + Assert
        mockMvc.perform(get("/api/courses/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.id").exists());
    }

    @Test
    void createReturns201WithLocation() throws Exception {
        // Arrange
        when(courseCommandService.create(any(CourseRequest.class))).thenReturn(CourseFixtures.javaResponse(1L));

        // Act + Assert
        mockMvc.perform(post("/api/courses").contentType(MediaType.APPLICATION_JSON).content(COURSE_JSON))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/courses/1"))
                .andExpect(jsonPath("$.id").value(1));
    }

    @Test
    void createReturns409WhenTitleIsTaken() throws Exception {
        // Arrange
        when(courseCommandService.create(any(CourseRequest.class)))
                .thenThrow(new CourseAlreadyExistsException("Java F1"));

        // Act + Assert
        mockMvc.perform(post("/api/courses").contentType(MediaType.APPLICATION_JSON).content(COURSE_JSON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Course with title 'Java F1' already exists"));
    }

    @Test
    void createReturns400WithFieldErrorsWhenCapacityIsZero() throws Exception {
        // Arrange
        String invalidJson = """
                {"title": "x", "price": 1, "capacity": 0}
                """;

        // Act + Assert
        mockMvc.perform(post("/api/courses").contentType(MediaType.APPLICATION_JSON).content(invalidJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Request validation failed"))
                .andExpect(jsonPath("$.errors.capacity").exists());
        verify(courseCommandService, never()).create(any(CourseRequest.class));
    }

    @Test
    void createReturns400WithFieldErrorsWhenBodyIsEmptyObject() throws Exception {
        // Act + Assert
        mockMvc.perform(post("/api/courses").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.title").exists())
                .andExpect(jsonPath("$.errors.price").exists())
                .andExpect(jsonPath("$.errors.capacity").exists())
                .andExpect(jsonPath("$.errors.teacherId").exists());
        verify(courseCommandService, never()).create(any(CourseRequest.class));
    }

    @Test
    void createReturns400WhenTitleIsTooLongOrPriceIsNegative() throws Exception {
        // Arrange
        String invalidJson = """
                {"title": "%s", "price": -1, "capacity": 1}
                """.formatted("a".repeat(121));

        // Act + Assert
        mockMvc.perform(post("/api/courses").contentType(MediaType.APPLICATION_JSON).content(invalidJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.title").exists())
                .andExpect(jsonPath("$.errors.price").exists());
        verify(courseCommandService, never()).create(any(CourseRequest.class));
    }

    @Test
    void createReturns400WhenBodyIsUnreadable() throws Exception {
        // Act + Assert
        mockMvc.perform(post("/api/courses").contentType(MediaType.APPLICATION_JSON).content("{not json"))
                .andExpect(status().isBadRequest());
        verify(courseCommandService, never()).create(any(CourseRequest.class));
    }

    @Test
    void updateReturns200WithUpdatedCourse() throws Exception {
        // Arrange
        when(courseCommandService.update(eq(1L), any(CourseRequest.class)))
                .thenReturn(CourseFixtures.javaResponse(1L));

        // Act + Assert
        mockMvc.perform(put("/api/courses/1").principal(ADMIN).contentType(MediaType.APPLICATION_JSON).content(COURSE_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Java F1"));
    }

    @Test
    void updateReturns404WhenCourseIsMissing() throws Exception {
        // Arrange
        when(courseCommandService.update(eq(99L), any(CourseRequest.class)))
                .thenThrow(new CourseNotFoundException(99L));

        // Act + Assert
        mockMvc.perform(put("/api/courses/99").principal(ADMIN).contentType(MediaType.APPLICATION_JSON).content(COURSE_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Course with id 99 was not found"));
    }

    @Test
    void updateReturns409WhenTitleBelongsToAnotherCourse() throws Exception {
        // Arrange
        when(courseCommandService.update(eq(2L), any(CourseRequest.class)))
                .thenThrow(new CourseAlreadyExistsException("Java F1"));

        // Act + Assert
        mockMvc.perform(put("/api/courses/2").principal(ADMIN).contentType(MediaType.APPLICATION_JSON).content(COURSE_JSON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Course with title 'Java F1' already exists"));
    }

    @Test
    void updateByTeacherGoesThroughTheOwnerRuleWithTheTokenUser() throws Exception {
        // Arrange
        CurrentUser expected = new CurrentUser("sub-ana", "sub-ana@school.test", "sub-ana");
        when(courseCommandService.updateOwn(eq(1L), any(CourseRequest.class), eq(expected)))
                .thenReturn(CourseFixtures.javaResponse(1L));

        // Act + Assert
        mockMvc.perform(put("/api/courses/1").principal(TEACHER).contentType(MediaType.APPLICATION_JSON)
                        .content(COURSE_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Java F1"));
        verify(courseCommandService, never()).update(eq(1L), any(CourseRequest.class));
    }

    @Test
    void updateByAdminDoesNotUseTheOwnerRule() throws Exception {
        // Arrange
        when(courseCommandService.update(eq(1L), any(CourseRequest.class)))
                .thenReturn(CourseFixtures.javaResponse(1L));

        // Act + Assert
        mockMvc.perform(put("/api/courses/1").principal(ADMIN).contentType(MediaType.APPLICATION_JSON)
                        .content(COURSE_JSON))
                .andExpect(status().isOk());
        verify(courseCommandService, never()).updateOwn(any(), any(), any());
    }

    @Test
    void updateReturns403WhenTheCourseIsNotTheTeachers() throws Exception {
        // Arrange
        when(courseCommandService.updateOwn(eq(2L), any(CourseRequest.class), any(CurrentUser.class)))
                .thenThrow(new CourseNotOwnedException());

        // Act + Assert
        mockMvc.perform(put("/api/courses/2").principal(TEACHER).contentType(MediaType.APPLICATION_JSON)
                        .content(COURSE_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.detail").value("You can only modify your own courses"));
    }

    @Test
    void updateReturns403WhenTheTeacherTriesToChangeTheTeacher() throws Exception {
        // Arrange
        when(courseCommandService.updateOwn(eq(1L), any(CourseRequest.class), any(CurrentUser.class)))
                .thenThrow(new CourseTeacherChangeNotAllowedException());

        // Act + Assert
        mockMvc.perform(put("/api/courses/1").principal(TEACHER).contentType(MediaType.APPLICATION_JSON)
                        .content(COURSE_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("A teacher cannot change the teacher of a course"));
    }

    @Test
    void updateReturns400WhenBodyIsInvalid() throws Exception {
        // Act + Assert
        mockMvc.perform(put("/api/courses/1").principal(ADMIN).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.title").exists());
        verify(courseCommandService, never()).update(eq(1L), any(CourseRequest.class));
    }

    @Test
    void deleteReturns204WhenCourseExists() throws Exception {
        // Act + Assert
        mockMvc.perform(delete("/api/courses/1"))
                .andExpect(status().isNoContent());
        verify(courseCommandService).delete(1L);
    }

    @Test
    void deleteReturns404WhenCourseIsMissing() throws Exception {
        // Arrange
        doThrow(new CourseNotFoundException(99L)).when(courseCommandService).delete(99L);

        // Act + Assert
        mockMvc.perform(delete("/api/courses/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Course with id 99 was not found"));
    }
    @Test
    void updateReturns409WhenCapacityIsBelowTheActiveEnrollments() throws Exception {
        // Arrange
        when(courseCommandService.update(eq(2L), any(CourseRequest.class)))
                .thenThrow(new CourseCapacityBelowEnrollmentsException(5, 7));

        // Act + Assert
        mockMvc.perform(put("/api/courses/2").principal(ADMIN).contentType(MediaType.APPLICATION_JSON).content(COURSE_JSON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Capacity 5 is below the 7 active enrollments of the course"))
                .andExpect(jsonPath("$.instance").value("/api/courses/2"));
    }

    @Test
    void deleteReturns409WhenTheCourseHasEnrollments() throws Exception {
        // Arrange
        doThrow(new CourseHasEnrollmentsException(3L)).when(courseCommandService).delete(3L);

        // Act + Assert
        mockMvc.perform(delete("/api/courses/3"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Course with id 3 has enrollments and cannot be deleted"))
                .andExpect(jsonPath("$.instance").value("/api/courses/3"));
    }
}

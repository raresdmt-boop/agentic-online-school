package ro.mycode.onlineschool.teachers.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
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
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import ro.mycode.onlineschool.teachers.TeacherFixtures;
import ro.mycode.onlineschool.teachers.dto.TeacherRequest;
import ro.mycode.onlineschool.teachers.exceptions.TeacherAlreadyExistsException;
import ro.mycode.onlineschool.teachers.exceptions.TeacherHasCoursesException;
import ro.mycode.onlineschool.teachers.exceptions.TeacherNotFoundException;
import ro.mycode.onlineschool.teachers.service.TeacherCommandService;
import ro.mycode.onlineschool.teachers.service.TeacherQueryService;

@AutoConfigureMockMvc(addFilters = false)
@WebMvcTest(TeacherController.class)
class TeacherControllerTest {

    private static final String TEACHER_JSON = """
            {"fullName": "Ana Pop", "email": "ana@school.test"}
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TeacherQueryService teacherQueryService;

    @MockitoBean
    private TeacherCommandService teacherCommandService;

    @Test
    void findAllReturns200WithTeachers() throws Exception {
        // Arrange
        when(teacherQueryService.findAll()).thenReturn(List.of(TeacherFixtures.anaResponse(1L)));

        // Act + Assert
        mockMvc.perform(get("/api/teachers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].fullName").value("Ana Pop"));
    }

    @Test
    void findByIdReturns404WhenTeacherIsMissing() throws Exception {
        // Arrange
        when(teacherQueryService.findById(999999L)).thenThrow(new TeacherNotFoundException(999999L));

        // Act + Assert
        mockMvc.perform(get("/api/teachers/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Teacher with id 999999 was not found"));
    }

    @Test
    void findByIdReturns400WhenIdIsNotNumeric() throws Exception {
        // Act + Assert
        mockMvc.perform(get("/api/teachers/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.id").exists());
    }

    @Test
    void createReturns201WithLocation() throws Exception {
        // Arrange
        when(teacherCommandService.create(any(TeacherRequest.class))).thenReturn(TeacherFixtures.anaResponse(1L));

        // Act + Assert
        mockMvc.perform(post("/api/teachers").contentType(MediaType.APPLICATION_JSON).content(TEACHER_JSON))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/teachers/1"))
                .andExpect(jsonPath("$.email").value("ana@school.test"));
    }

    @Test
    void createReturns409WhenEmailIsTaken() throws Exception {
        // Arrange
        when(teacherCommandService.create(any(TeacherRequest.class)))
                .thenThrow(new TeacherAlreadyExistsException("ana@school.test"));

        // Act + Assert
        mockMvc.perform(post("/api/teachers").contentType(MediaType.APPLICATION_JSON).content(TEACHER_JSON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Teacher with email 'ana@school.test' already exists"));
    }

    @Test
    void createReturns400WithFieldErrorsWhenBodyIsEmptyObject() throws Exception {
        // Act + Assert
        mockMvc.perform(post("/api/teachers").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.fullName").exists())
                .andExpect(jsonPath("$.errors.email").exists());
        verifyNoInteractions(teacherCommandService);
    }

    @Test
    void createReturns400WhenNameIsTooLongOrEmailIsInvalid() throws Exception {
        // Arrange
        String invalidJson = """
                {"fullName": "%s", "email": "not-an-email"}
                """.formatted("a".repeat(121));

        // Act + Assert
        mockMvc.perform(post("/api/teachers").contentType(MediaType.APPLICATION_JSON).content(invalidJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.fullName").exists())
                .andExpect(jsonPath("$.errors.email").exists());
        verifyNoInteractions(teacherCommandService);
    }

    @Test
    void updateReturns200WithTeacher() throws Exception {
        // Arrange
        when(teacherCommandService.update(eq(1L), any(TeacherRequest.class)))
                .thenReturn(TeacherFixtures.anaResponse(1L));

        // Act + Assert
        mockMvc.perform(put("/api/teachers/1").contentType(MediaType.APPLICATION_JSON).content(TEACHER_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1));
    }

    @Test
    void deleteReturns204() throws Exception {
        // Act + Assert
        mockMvc.perform(delete("/api/teachers/1"))
                .andExpect(status().isNoContent());
        verify(teacherCommandService).delete(1L);
    }

    @Test
    void deleteReturns409WhenTeacherHasCourses() throws Exception {
        // Arrange
        doThrow(new TeacherHasCoursesException(1L)).when(teacherCommandService).delete(1L);

        // Act + Assert
        mockMvc.perform(delete("/api/teachers/1"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Teacher with id 1 has courses and cannot be deleted"));
    }
}

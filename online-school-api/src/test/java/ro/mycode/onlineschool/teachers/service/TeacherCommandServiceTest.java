package ro.mycode.onlineschool.teachers.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ro.mycode.onlineschool.courses.repository.CourseRepository;
import ro.mycode.onlineschool.teachers.TeacherFixtures;
import ro.mycode.onlineschool.teachers.dto.TeacherRequest;
import ro.mycode.onlineschool.teachers.dto.TeacherResponse;
import ro.mycode.onlineschool.teachers.exceptions.TeacherAlreadyExistsException;
import ro.mycode.onlineschool.teachers.exceptions.TeacherHasCoursesException;
import ro.mycode.onlineschool.teachers.exceptions.TeacherNotFoundException;
import ro.mycode.onlineschool.teachers.model.Teacher;
import ro.mycode.onlineschool.teachers.repository.TeacherRepository;

@ExtendWith(MockitoExtension.class)
class TeacherCommandServiceTest {

    @Mock
    private TeacherRepository teacherRepository;

    @Mock
    private CourseRepository courseRepository;

    @InjectMocks
    private TeacherCommandServiceImpl teacherCommandService;

    @Test
    void createSavesTeacherWhenEmailIsFree() {
        // Arrange
        when(teacherRepository.existsByEmail("ana@school.test")).thenReturn(false);
        when(teacherRepository.save(any(Teacher.class))).thenReturn(TeacherFixtures.ana(1L));

        // Act
        TeacherResponse created = teacherCommandService.create(TeacherFixtures.anaRequest());

        // Assert
        assertThat(created).isEqualTo(TeacherFixtures.anaResponse(1L));
    }

    @Test
    void createThrowsWhenEmailIsTaken() {
        // Arrange
        when(teacherRepository.existsByEmail("ana@school.test")).thenReturn(true);

        // Act + Assert
        assertThatThrownBy(() -> teacherCommandService.create(TeacherFixtures.anaRequest()))
                .isInstanceOf(TeacherAlreadyExistsException.class)
                .hasMessage("Teacher with email 'ana@school.test' already exists");
        verify(teacherRepository, never()).save(any(Teacher.class));
    }

    @Test
    void updateCopiesRequestFieldsOntoExistingTeacher() {
        // Arrange
        TeacherRequest request = new TeacherRequest("Ana Maria Pop", "ana.maria@school.test");
        when(teacherRepository.findById(1L)).thenReturn(Optional.of(TeacherFixtures.ana(1L)));
        when(teacherRepository.existsByEmailAndIdNot("ana.maria@school.test", 1L)).thenReturn(false);
        when(teacherRepository.save(any(Teacher.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        TeacherResponse updated = teacherCommandService.update(1L, request);

        // Assert
        assertThat(updated).isEqualTo(new TeacherResponse(1L, "Ana Maria Pop", "ana.maria@school.test"));
    }

    @Test
    void updateThrowsWhenTeacherIsMissing() {
        // Arrange
        when(teacherRepository.findById(99L)).thenReturn(Optional.empty());

        // Act + Assert
        assertThatThrownBy(() -> teacherCommandService.update(99L, TeacherFixtures.anaRequest()))
                .isInstanceOf(TeacherNotFoundException.class)
                .hasMessage("Teacher with id 99 was not found");
        verify(teacherRepository, never()).save(any(Teacher.class));
    }

    @Test
    void updateThrowsWhenEmailBelongsToAnotherTeacher() {
        // Arrange
        when(teacherRepository.findById(2L)).thenReturn(Optional.of(TeacherFixtures.dan(2L)));
        when(teacherRepository.existsByEmailAndIdNot("ana@school.test", 2L)).thenReturn(true);

        // Act + Assert
        assertThatThrownBy(() -> teacherCommandService.update(2L, TeacherFixtures.anaRequest()))
                .isInstanceOf(TeacherAlreadyExistsException.class);
        verify(teacherRepository, never()).save(any(Teacher.class));
    }

    @Test
    void deleteRemovesTeacherWithoutCourses() {
        // Arrange
        Teacher teacher = TeacherFixtures.ana(1L);
        when(teacherRepository.findById(1L)).thenReturn(Optional.of(teacher));
        when(courseRepository.existsByTeacherId(1L)).thenReturn(false);

        // Act
        teacherCommandService.delete(1L);

        // Assert
        verify(teacherRepository).delete(teacher);
    }

    @Test
    void deleteThrowsWhenTeacherHasCourses() {
        // Arrange
        when(teacherRepository.findById(1L)).thenReturn(Optional.of(TeacherFixtures.ana(1L)));
        when(courseRepository.existsByTeacherId(1L)).thenReturn(true);

        // Act + Assert
        assertThatThrownBy(() -> teacherCommandService.delete(1L))
                .isInstanceOf(TeacherHasCoursesException.class)
                .hasMessage("Teacher with id 1 has courses and cannot be deleted");
        verify(teacherRepository, never()).delete(any(Teacher.class));
    }

    @Test
    void deleteThrowsWhenTeacherIsMissing() {
        // Arrange
        when(teacherRepository.findById(99L)).thenReturn(Optional.empty());

        // Act + Assert
        assertThatThrownBy(() -> teacherCommandService.delete(99L))
                .isInstanceOf(TeacherNotFoundException.class);
        verify(teacherRepository, never()).delete(any(Teacher.class));
    }
}

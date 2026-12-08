package ro.mycode.onlineschool.teachers.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ro.mycode.onlineschool.teachers.TeacherFixtures;
import ro.mycode.onlineschool.teachers.dto.TeacherResponse;
import ro.mycode.onlineschool.teachers.exceptions.TeacherNotFoundException;
import ro.mycode.onlineschool.teachers.repository.TeacherRepository;

@ExtendWith(MockitoExtension.class)
class TeacherQueryServiceTest {

    @Mock
    private TeacherRepository teacherRepository;

    @InjectMocks
    private TeacherQueryServiceImpl teacherQueryService;

    @Test
    void findAllMapsTeachersKeepingRepositoryOrder() {
        // Arrange
        when(teacherRepository.findAllByOrderByFullNameAscIdAsc())
                .thenReturn(List.of(TeacherFixtures.ana(1L), TeacherFixtures.dan(2L)));

        // Act
        List<TeacherResponse> teachers = teacherQueryService.findAll();

        // Assert
        assertThat(teachers).extracting(TeacherResponse::fullName).containsExactly("Ana Pop", "Dan Ilie");
    }

    @Test
    void findByIdReturnsTheTeacher() {
        // Arrange
        when(teacherRepository.findById(1L)).thenReturn(Optional.of(TeacherFixtures.ana(1L)));

        // Act + Assert
        assertThat(teacherQueryService.findById(1L)).isEqualTo(TeacherFixtures.anaResponse(1L));
    }

    @Test
    void findByIdThrowsWhenTeacherIsMissing() {
        // Arrange
        when(teacherRepository.findById(99L)).thenReturn(Optional.empty());

        // Act + Assert
        assertThatThrownBy(() -> teacherQueryService.findById(99L))
                .isInstanceOf(TeacherNotFoundException.class)
                .hasMessage("Teacher with id 99 was not found");
    }
}

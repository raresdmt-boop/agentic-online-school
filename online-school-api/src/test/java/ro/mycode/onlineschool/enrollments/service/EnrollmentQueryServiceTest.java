package ro.mycode.onlineschool.enrollments.service;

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
import ro.mycode.onlineschool.enrollments.EnrollmentFixtures;
import ro.mycode.onlineschool.enrollments.dto.EnrollmentResponse;
import ro.mycode.onlineschool.enrollments.exceptions.EnrollmentNotFoundException;
import ro.mycode.onlineschool.enrollments.model.EnrollmentStatus;
import ro.mycode.onlineschool.enrollments.repository.EnrollmentRepository;

@ExtendWith(MockitoExtension.class)
class EnrollmentQueryServiceTest {

    @Mock
    private EnrollmentRepository enrollmentRepository;

    @InjectMocks
    private EnrollmentQueryServiceImpl service;

    @Test
    void findMineMapsTheRepositoryOrder() {
        // Arrange
        when(enrollmentRepository.findAllByStudentIdOrderByCreatedAtDescIdDesc("sub-student")).thenReturn(List.of(
                EnrollmentFixtures.enrollment(9L, EnrollmentStatus.ACTIVE),
                EnrollmentFixtures.enrollment(3L, EnrollmentStatus.CANCELLED)));

        // Act
        List<EnrollmentResponse> mine = service.findMine(EnrollmentFixtures.STUDENT);

        // Assert
        assertThat(mine).extracting(EnrollmentResponse::id).containsExactly(9L, 3L);
        assertThat(mine.get(0)).isEqualTo(EnrollmentFixtures.response(9L, EnrollmentStatus.ACTIVE));
    }

    @Test
    void findMineReturnsAnEmptyListWithoutEnrollments() {
        // Arrange
        when(enrollmentRepository.findAllByStudentIdOrderByCreatedAtDescIdDesc("sub-student")).thenReturn(List.of());

        // Act + Assert
        assertThat(service.findMine(EnrollmentFixtures.STUDENT)).isEmpty();
    }

    @Test
    void findMineByIdReturnsTheEnrollmentOfTheStudent() {
        // Arrange
        when(enrollmentRepository.findByIdAndStudentId(7L, "sub-student"))
                .thenReturn(Optional.of(EnrollmentFixtures.enrollment(7L, EnrollmentStatus.ACTIVE)));

        // Act + Assert
        assertThat(service.findMineById(EnrollmentFixtures.STUDENT, 7L))
                .isEqualTo(EnrollmentFixtures.response(7L, EnrollmentStatus.ACTIVE));
    }

    @Test
    void findMineByIdThrowsNotFoundWhenItIsNotTheStudents() {
        // Arrange
        when(enrollmentRepository.findByIdAndStudentId(7L, "sub-student")).thenReturn(Optional.empty());

        // Act + Assert
        assertThatThrownBy(() -> service.findMineById(EnrollmentFixtures.STUDENT, 7L))
                .isInstanceOf(EnrollmentNotFoundException.class)
                .hasMessage("Enrollment with id 7 was not found");
    }
}

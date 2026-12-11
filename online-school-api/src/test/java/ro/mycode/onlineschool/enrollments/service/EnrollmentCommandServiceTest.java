package ro.mycode.onlineschool.enrollments.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ro.mycode.onlineschool.courses.CourseFixtures;
import ro.mycode.onlineschool.courses.exceptions.CourseNotFoundException;
import ro.mycode.onlineschool.courses.model.Course;
import ro.mycode.onlineschool.courses.repository.CourseRepository;
import ro.mycode.onlineschool.enrollments.EnrollmentFixtures;
import ro.mycode.onlineschool.enrollments.dto.EnrollmentResponse;
import ro.mycode.onlineschool.enrollments.exceptions.AlreadyEnrolledException;
import ro.mycode.onlineschool.enrollments.exceptions.CourseFullException;
import ro.mycode.onlineschool.enrollments.exceptions.EnrollmentNotActiveException;
import ro.mycode.onlineschool.enrollments.exceptions.EnrollmentNotFoundException;
import ro.mycode.onlineschool.enrollments.model.Enrollment;
import ro.mycode.onlineschool.enrollments.model.EnrollmentStatus;
import ro.mycode.onlineschool.enrollments.repository.EnrollmentRepository;

@ExtendWith(MockitoExtension.class)
class EnrollmentCommandServiceTest {

    @Mock
    private EnrollmentRepository enrollmentRepository;

    @Mock
    private CourseRepository courseRepository;

    @InjectMocks
    private EnrollmentCommandServiceImpl service;

    @Nested
    class Enroll {

        @Test
        void savesAnActiveEnrollmentWithThePriceOfTheCourseAndTheStudentFromTheToken() {
            // Arrange
            Course course = CourseFixtures.java(1L);
            when(courseRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(course));
            when(enrollmentRepository.existsByStudentIdAndCourseIdAndStatus("sub-student", 1L,
                    EnrollmentStatus.ACTIVE)).thenReturn(false);
            when(enrollmentRepository.countByCourseIdAndStatus(1L, EnrollmentStatus.ACTIVE)).thenReturn(4L);
            when(enrollmentRepository.save(any(Enrollment.class))).thenAnswer(invocation -> {
                Enrollment saved = invocation.getArgument(0);
                saved.setId(7L);
                return saved;
            });

            // Act
            EnrollmentResponse response = service.enroll(EnrollmentFixtures.STUDENT, 1L);

            // Assert
            ArgumentCaptor<Enrollment> saved = ArgumentCaptor.forClass(Enrollment.class);
            verify(enrollmentRepository).save(saved.capture());
            assertThat(saved.getValue().getStatus()).isEqualTo(EnrollmentStatus.ACTIVE);
            assertThat(saved.getValue().getPricePaid()).isEqualByComparingTo(new BigDecimal("100.00"));
            assertThat(saved.getValue().getStudentId()).isEqualTo("sub-student");
            assertThat(saved.getValue().getStudentEmail()).isEqualTo("student@school.test");
            assertThat(saved.getValue().getStudentName()).isEqualTo("Student One");
            assertThat(saved.getValue().getCourse()).isSameAs(course);
            assertThat(response.id()).isEqualTo(7L);
            assertThat(response.courseTitle()).isEqualTo("Java F1");
        }

        @Test
        void locksTheCourseBeforeCountingTheSeatsAndSaving() {
            // Arrange
            when(courseRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(CourseFixtures.java(1L)));
            when(enrollmentRepository.countByCourseIdAndStatus(1L, EnrollmentStatus.ACTIVE)).thenReturn(0L);
            when(enrollmentRepository.save(any(Enrollment.class))).thenAnswer(invocation -> invocation.getArgument(0));

            // Act
            service.enroll(EnrollmentFixtures.STUDENT, 1L);

            // Assert
            InOrder order = inOrder(courseRepository, enrollmentRepository);
            order.verify(courseRepository).findByIdForUpdate(1L);
            order.verify(enrollmentRepository).countByCourseIdAndStatus(1L, EnrollmentStatus.ACTIVE);
            order.verify(enrollmentRepository).save(any(Enrollment.class));
        }

        @Test
        void takesTheLastSeat() {
            // Arrange
            when(courseRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(CourseFixtures.java(1L)));
            when(enrollmentRepository.countByCourseIdAndStatus(1L, EnrollmentStatus.ACTIVE)).thenReturn(4L);
            when(enrollmentRepository.save(any(Enrollment.class))).thenAnswer(invocation -> invocation.getArgument(0));

            // Act
            EnrollmentResponse response = service.enroll(EnrollmentFixtures.STUDENT, 1L);

            // Assert
            assertThat(response.status()).isEqualTo(EnrollmentStatus.ACTIVE);
        }

        @Test
        void throwsNotFoundForAMissingCourseAndSavesNothing() {
            // Arrange
            when(courseRepository.findByIdForUpdate(99L)).thenReturn(Optional.empty());

            // Act + Assert
            assertThatThrownBy(() -> service.enroll(EnrollmentFixtures.STUDENT, 99L))
                    .isInstanceOf(CourseNotFoundException.class)
                    .hasMessage("Course with id 99 was not found");
            verify(enrollmentRepository, never()).save(any(Enrollment.class));
        }

        @Test
        void throwsConflictWhenTheCourseIsFullAndSavesNothing() {
            // Arrange
            when(courseRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(CourseFixtures.java(1L)));
            when(enrollmentRepository.countByCourseIdAndStatus(1L, EnrollmentStatus.ACTIVE)).thenReturn(5L);

            // Act + Assert
            assertThatThrownBy(() -> service.enroll(EnrollmentFixtures.STUDENT, 1L))
                    .isInstanceOf(CourseFullException.class)
                    .hasMessage("Course 'Java F1' is full");
            verify(enrollmentRepository, never()).save(any(Enrollment.class));
        }

        @Test
        void throwsConflictWhenTheStudentAlreadyHasAnActiveEnrollmentAndSavesNothing() {
            // Arrange
            when(courseRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(CourseFixtures.java(1L)));
            when(enrollmentRepository.existsByStudentIdAndCourseIdAndStatus("sub-student", 1L,
                    EnrollmentStatus.ACTIVE)).thenReturn(true);

            // Act + Assert
            assertThatThrownBy(() -> service.enroll(EnrollmentFixtures.STUDENT, 1L))
                    .isInstanceOf(AlreadyEnrolledException.class)
                    .hasMessage("You already have an active enrollment in course 'Java F1'");
            verify(enrollmentRepository, never()).save(any(Enrollment.class));
        }
    }

    @Nested
    class Cancel {

        @Test
        void turnsAnActiveEnrollmentIntoCancelled() {
            // Arrange
            when(enrollmentRepository.findByIdAndStudentIdForUpdate(7L, "sub-student"))
                    .thenReturn(Optional.of(EnrollmentFixtures.enrollment(7L, EnrollmentStatus.ACTIVE)));
            when(enrollmentRepository.save(any(Enrollment.class))).thenAnswer(invocation -> invocation.getArgument(0));

            // Act
            EnrollmentResponse response = service.cancel(EnrollmentFixtures.STUDENT, 7L);

            // Assert
            assertThat(response.status()).isEqualTo(EnrollmentStatus.CANCELLED);
            verify(enrollmentRepository).save(any(Enrollment.class));
        }

        @Test
        void throwsNotFoundWhenTheEnrollmentIsNotTheStudents() {
            // Arrange
            when(enrollmentRepository.findByIdAndStudentIdForUpdate(7L, "sub-student")).thenReturn(Optional.empty());

            // Act + Assert
            assertThatThrownBy(() -> service.cancel(EnrollmentFixtures.STUDENT, 7L))
                    .isInstanceOf(EnrollmentNotFoundException.class)
                    .hasMessage("Enrollment with id 7 was not found");
            verify(enrollmentRepository, never()).save(any(Enrollment.class));
        }

        @Test
        void throwsConflictForACompletedEnrollmentAndKeepsItCompleted() {
            // Arrange
            Enrollment completed = EnrollmentFixtures.enrollment(7L, EnrollmentStatus.COMPLETED);
            when(enrollmentRepository.findByIdAndStudentIdForUpdate(7L, "sub-student"))
                    .thenReturn(Optional.of(completed));

            // Act + Assert
            assertThatThrownBy(() -> service.cancel(EnrollmentFixtures.STUDENT, 7L))
                    .isInstanceOf(EnrollmentNotActiveException.class)
                    .hasMessage("Enrollment 7 is COMPLETED, only an ACTIVE enrollment can change status");
            assertThat(completed.getStatus()).isEqualTo(EnrollmentStatus.COMPLETED);
            verify(enrollmentRepository, never()).save(any(Enrollment.class));
        }

        @Test
        void throwsConflictForAnAlreadyCancelledEnrollment() {
            // Arrange
            when(enrollmentRepository.findByIdAndStudentIdForUpdate(7L, "sub-student"))
                    .thenReturn(Optional.of(EnrollmentFixtures.enrollment(7L, EnrollmentStatus.CANCELLED)));

            // Act + Assert
            assertThatThrownBy(() -> service.cancel(EnrollmentFixtures.STUDENT, 7L))
                    .isInstanceOf(EnrollmentNotActiveException.class)
                    .hasMessage("Enrollment 7 is CANCELLED, only an ACTIVE enrollment can change status");
            verify(enrollmentRepository, never()).save(any(Enrollment.class));
        }
    }
}

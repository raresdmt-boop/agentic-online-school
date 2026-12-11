package ro.mycode.onlineschool.courses.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ro.mycode.onlineschool.courses.CourseFixtures;
import ro.mycode.onlineschool.courses.dto.CourseRequest;
import ro.mycode.onlineschool.courses.dto.CourseResponse;
import ro.mycode.onlineschool.courses.exceptions.CourseAlreadyExistsException;
import ro.mycode.onlineschool.courses.exceptions.CourseCapacityBelowEnrollmentsException;
import ro.mycode.onlineschool.courses.exceptions.CourseHasEnrollmentsException;
import ro.mycode.onlineschool.courses.exceptions.CourseNotFoundException;
import ro.mycode.onlineschool.courses.model.Course;
import ro.mycode.onlineschool.courses.repository.CourseRepository;
import ro.mycode.onlineschool.enrollments.model.EnrollmentStatus;
import ro.mycode.onlineschool.enrollments.repository.EnrollmentRepository;
import ro.mycode.onlineschool.enrollments.service.SeatRules;
import ro.mycode.onlineschool.teachers.TeacherFixtures;
import ro.mycode.onlineschool.teachers.exceptions.TeacherNotFoundException;
import ro.mycode.onlineschool.teachers.repository.TeacherRepository;
import ro.mycode.onlineschool.teachers.service.TeacherAccountCommandService;
import ro.mycode.onlineschool.users.model.CurrentUser;
import ro.mycode.onlineschool.courses.exceptions.CourseNotOwnedException;
import ro.mycode.onlineschool.courses.exceptions.CourseTeacherChangeNotAllowedException;

@ExtendWith(MockitoExtension.class)
class CourseCommandServiceTest {

    @Mock
    private CourseRepository courseRepository;

    @Mock
    private TeacherRepository teacherRepository;

    @Mock
    private EnrollmentRepository enrollmentRepository;

    @Mock
    private TeacherAccountCommandService teacherAccountCommandService;

    private CourseCommandServiceImpl courseCommandService;

    @BeforeEach
    void setUp() {
        courseCommandService = new CourseCommandServiceImpl(courseRepository, teacherRepository,
                enrollmentRepository, teacherAccountCommandService, new SeatRules(enrollmentRepository));
    }

    @Test
    void createSavesCourseWithItsTeacher() {
        // Arrange
        when(courseRepository.existsByTitle("Java F1")).thenReturn(false);
        when(teacherRepository.findById(1L)).thenReturn(Optional.of(TeacherFixtures.ana(1L)));
        when(courseRepository.save(any(Course.class))).thenReturn(CourseFixtures.java(1L));

        // Act
        CourseResponse created = courseCommandService.create(CourseFixtures.javaRequest());

        // Assert
        assertThat(created).isEqualTo(CourseFixtures.javaResponse(1L));
        ArgumentCaptor<Course> saved = ArgumentCaptor.forClass(Course.class);
        verify(courseRepository).save(saved.capture());
        assertThat(saved.getValue().getTeacher().getId()).isEqualTo(1L);
    }

    @Test
    void createThrowsWhenTitleIsTaken() {
        // Arrange
        when(courseRepository.existsByTitle("Java F1")).thenReturn(true);

        // Act + Assert
        assertThatThrownBy(() -> courseCommandService.create(CourseFixtures.javaRequest()))
                .isInstanceOf(CourseAlreadyExistsException.class)
                .hasMessage("Course with title 'Java F1' already exists");
        verify(courseRepository, never()).save(any(Course.class));
    }

    @Test
    void createThrowsWhenTeacherIsMissing() {
        // Arrange
        when(courseRepository.existsByTitle("Java F1")).thenReturn(false);
        when(teacherRepository.findById(1L)).thenReturn(Optional.empty());

        // Act + Assert
        assertThatThrownBy(() -> courseCommandService.create(CourseFixtures.javaRequest()))
                .isInstanceOf(TeacherNotFoundException.class)
                .hasMessage("Teacher with id 1 was not found");
        verify(courseRepository, never()).save(any(Course.class));
    }

    @Test
    void updateReturnsSeatsLeftAfterTheActiveEnrollments() {
        // Arrange
        when(courseRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(CourseFixtures.java(1L)));
        when(courseRepository.existsByTitleAndIdNot("Java F1", 1L)).thenReturn(false);
        when(teacherRepository.findById(1L)).thenReturn(Optional.of(TeacherFixtures.ana(1L)));
        when(courseRepository.save(any(Course.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(enrollmentRepository.countByCourseIdAndStatus(1L, EnrollmentStatus.ACTIVE)).thenReturn(2L);

        // Act
        CourseResponse updated = courseCommandService.update(1L, CourseFixtures.javaRequest());

        // Assert
        assertThat(updated.capacity()).isEqualTo(5);
        assertThat(updated.availableSeats()).isEqualTo(3);
    }

    @Test
    void updateCopiesRequestFieldsOntoExistingCourse() {
        // Arrange
        CourseRequest request = new CourseRequest("Java Advanced", "Streams", new BigDecimal("250.00"), 8, 2L);
        when(courseRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(CourseFixtures.java(1L)));
        when(courseRepository.existsByTitleAndIdNot("Java Advanced", 1L)).thenReturn(false);
        when(teacherRepository.findById(2L)).thenReturn(Optional.of(TeacherFixtures.dan(2L)));
        when(courseRepository.save(any(Course.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        CourseResponse updated = courseCommandService.update(1L, request);

        // Assert
        ArgumentCaptor<Course> saved = ArgumentCaptor.forClass(Course.class);
        verify(courseRepository).save(saved.capture());
        assertThat(saved.getValue().getId()).isEqualTo(1L);
        assertThat(saved.getValue().getTitle()).isEqualTo("Java Advanced");
        assertThat(saved.getValue().getDescription()).isEqualTo("Streams");
        assertThat(saved.getValue().getPrice()).isEqualByComparingTo("250.00");
        assertThat(saved.getValue().getCapacity()).isEqualTo(8);
        assertThat(saved.getValue().getTeacher().getId()).isEqualTo(2L);
        assertThat(updated.availableSeats()).isEqualTo(8);
    }

    @Test
    void updateThrowsWhenCourseIsMissing() {
        // Arrange
        when(courseRepository.findByIdForUpdate(99L)).thenReturn(Optional.empty());

        // Act + Assert
        assertThatThrownBy(() -> courseCommandService.update(99L, CourseFixtures.javaRequest()))
                .isInstanceOf(CourseNotFoundException.class)
                .hasMessage("Course with id 99 was not found");
        verify(courseRepository, never()).save(any(Course.class));
    }

    @Test
    void updateThrowsWhenTitleBelongsToAnotherCourse() {
        // Arrange
        when(courseRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(CourseFixtures.spring(2L)));
        when(courseRepository.existsByTitleAndIdNot("Java F1", 2L)).thenReturn(true);

        // Act + Assert
        assertThatThrownBy(() -> courseCommandService.update(2L, CourseFixtures.javaRequest()))
                .isInstanceOf(CourseAlreadyExistsException.class);
        verify(courseRepository, never()).save(any(Course.class));
    }

    @Test
    void updateThrowsWhenTeacherIsMissingAndLeavesCourseUnchanged() {
        // Arrange
        Course spring = CourseFixtures.spring(2L);
        when(courseRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(spring));
        when(courseRepository.existsByTitleAndIdNot("Java F1", 2L)).thenReturn(false);
        when(teacherRepository.findById(1L)).thenReturn(Optional.empty());

        // Act + Assert
        assertThatThrownBy(() -> courseCommandService.update(2L, CourseFixtures.javaRequest()))
                .isInstanceOf(TeacherNotFoundException.class);
        assertThat(spring.getTitle()).isEqualTo("Spring Boot");
        verify(courseRepository, never()).save(any(Course.class));
    }

    private static final CurrentUser ANA_USER = new CurrentUser("sub-ana", "ana@school.test", "Ana Pop");

    @Test
    void updateOwnSavesWhenTheCourseBelongsToTheCallingTeacher() {
        // Arrange
        CourseRequest request = new CourseRequest("Java Renamed", "d", new BigDecimal("90.00"), 6, 1L);
        when(courseRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(CourseFixtures.java(1L)));
        when(teacherAccountCommandService.findOrLinkTeacher(ANA_USER))
                .thenReturn(Optional.of(TeacherFixtures.ana(1L)));
        when(courseRepository.existsByTitleAndIdNot("Java Renamed", 1L)).thenReturn(false);
        when(teacherRepository.findById(1L)).thenReturn(Optional.of(TeacherFixtures.ana(1L)));
        when(courseRepository.save(any(Course.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        CourseResponse updated = courseCommandService.updateOwn(1L, request, ANA_USER);

        // Assert
        assertThat(updated.title()).isEqualTo("Java Renamed");
        verify(courseRepository).save(any(Course.class));
    }

    @Test
    void updateOwnThrowsNotFoundBeforeLookingAtTheTeacher() {
        // Arrange
        when(courseRepository.findByIdForUpdate(99L)).thenReturn(Optional.empty());

        // Act + Assert
        assertThatThrownBy(() -> courseCommandService.updateOwn(99L, CourseFixtures.javaRequest(), ANA_USER))
                .isInstanceOf(CourseNotFoundException.class);
        verifyNoInteractions(teacherAccountCommandService);
        verify(courseRepository, never()).save(any(Course.class));
    }

    @Test
    void updateOwnThrowsForbiddenWhenTheAccountHasNoTeacherRecord() {
        // Arrange
        when(courseRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(CourseFixtures.java(1L)));
        when(teacherAccountCommandService.findOrLinkTeacher(ANA_USER)).thenReturn(Optional.empty());

        // Act + Assert
        assertThatThrownBy(() -> courseCommandService.updateOwn(1L, CourseFixtures.javaRequest(), ANA_USER))
                .isInstanceOf(CourseNotOwnedException.class)
                .hasMessage("You can only modify your own courses");
        verify(courseRepository, never()).save(any(Course.class));
    }

    @Test
    void updateOwnThrowsForbiddenWhenTheCourseBelongsToAnotherTeacher() {
        // Arrange
        Course spring = CourseFixtures.spring(2L);
        when(courseRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(spring));
        when(teacherAccountCommandService.findOrLinkTeacher(ANA_USER))
                .thenReturn(Optional.of(TeacherFixtures.ana(1L)));

        // Act + Assert
        assertThatThrownBy(() -> courseCommandService.updateOwn(2L, CourseFixtures.javaRequest(), ANA_USER))
                .isInstanceOf(CourseNotOwnedException.class);
        assertThat(spring.getTitle()).isEqualTo("Spring Boot");
        verify(courseRepository, never()).save(any(Course.class));
    }

    @Test
    void updateOwnThrowsForbiddenWhenTheRequestChangesTheTeacher() {
        // Arrange
        Course java = CourseFixtures.java(1L);
        CourseRequest request = new CourseRequest("Java F1", "d", new BigDecimal("100.00"), 5, 2L);
        when(courseRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(java));
        when(teacherAccountCommandService.findOrLinkTeacher(ANA_USER))
                .thenReturn(Optional.of(TeacherFixtures.ana(1L)));

        // Act + Assert
        assertThatThrownBy(() -> courseCommandService.updateOwn(1L, request, ANA_USER))
                .isInstanceOf(CourseTeacherChangeNotAllowedException.class)
                .hasMessage("A teacher cannot change the teacher of a course");
        assertThat(java.getTeacher().getId()).isEqualTo(1L);
        verify(courseRepository, never()).save(any(Course.class));
    }

    @Test
    void deleteRemovesExistingCourse() {
        // Arrange
        Course course = CourseFixtures.java(1L);
        when(courseRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(course));

        // Act
        courseCommandService.delete(1L);

        // Assert
        verify(courseRepository).delete(course);
    }

    @Test
    void deleteThrowsWhenCourseIsMissing() {
        // Arrange
        when(courseRepository.findByIdForUpdate(99L)).thenReturn(Optional.empty());

        // Act + Assert
        assertThatThrownBy(() -> courseCommandService.delete(99L))
                .isInstanceOf(CourseNotFoundException.class);
        verify(courseRepository, never()).delete(any(Course.class));
    }
    @Test
    void updateThrowsWhenCapacityIsBelowTheActiveEnrollmentsAndSavesNothing() {
        // Arrange
        CourseRequest request = new CourseRequest("Java F1", "Intro to Java", new BigDecimal("100.00"), 2, 1L);
        when(courseRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(CourseFixtures.java(1L)));
        when(teacherRepository.findById(1L)).thenReturn(Optional.of(TeacherFixtures.ana(1L)));
        when(enrollmentRepository.countByCourseIdAndStatus(1L, EnrollmentStatus.ACTIVE)).thenReturn(3L);

        // Act + Assert
        assertThatThrownBy(() -> courseCommandService.update(1L, request))
                .isInstanceOf(CourseCapacityBelowEnrollmentsException.class)
                .hasMessage("Capacity 2 is below the 3 active enrollments of the course");
        verify(courseRepository, never()).save(any(Course.class));
    }

    @Test
    void updateAllowsACapacityEqualToTheActiveEnrollments() {
        // Arrange
        CourseRequest request = new CourseRequest("Java F1", "Intro to Java", new BigDecimal("100.00"), 3, 1L);
        when(courseRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(CourseFixtures.java(1L)));
        when(teacherRepository.findById(1L)).thenReturn(Optional.of(TeacherFixtures.ana(1L)));
        when(enrollmentRepository.countByCourseIdAndStatus(1L, EnrollmentStatus.ACTIVE)).thenReturn(3L);
        when(courseRepository.save(any(Course.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        CourseResponse updated = courseCommandService.update(1L, request);

        // Assert
        assertThat(updated.capacity()).isEqualTo(3);
        assertThat(updated.availableSeats()).isZero();
    }

    @Test
    void deleteThrowsWhenTheCourseHasEnrollmentsAndDeletesNothing() {
        // Arrange
        when(courseRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(CourseFixtures.java(1L)));
        when(enrollmentRepository.existsByCourseId(1L)).thenReturn(true);

        // Act + Assert
        assertThatThrownBy(() -> courseCommandService.delete(1L))
                .isInstanceOf(CourseHasEnrollmentsException.class)
                .hasMessage("Course with id 1 has enrollments and cannot be deleted");
        verify(courseRepository, never()).delete(any(Course.class));
    }
}

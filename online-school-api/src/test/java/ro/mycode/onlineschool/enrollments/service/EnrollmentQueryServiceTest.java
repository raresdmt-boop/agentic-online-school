package ro.mycode.onlineschool.enrollments.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ro.mycode.onlineschool.enrollments.EnrollmentFixtures;
import ro.mycode.onlineschool.enrollments.dto.AdminEnrollmentSearchRequest;
import ro.mycode.onlineschool.enrollments.dto.EnrollmentResponse;
import ro.mycode.onlineschool.enrollments.dto.TeachingEnrollmentSearchRequest;
import ro.mycode.onlineschool.enrollments.exceptions.EnrollmentNotFoundException;
import ro.mycode.onlineschool.enrollments.model.EnrollmentStatus;
import ro.mycode.onlineschool.enrollments.model.Enrollment;
import ro.mycode.onlineschool.enrollments.repository.EnrollmentRepository;
import ro.mycode.onlineschool.system.PageResponse;
import ro.mycode.onlineschool.teachers.TeacherFixtures;
import ro.mycode.onlineschool.teachers.service.TeacherAccountCommandService;
import ro.mycode.onlineschool.users.model.CurrentUser;

@ExtendWith(MockitoExtension.class)
class EnrollmentQueryServiceTest {

    @Mock
    private EnrollmentRepository enrollmentRepository;

    @Mock
    private TeacherAccountCommandService teacherAccountCommandService;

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
    @Test
    @SuppressWarnings("unchecked")
    void searchTeachingPagesTheEnrollmentsNewestFirstForTheTeacherOfTheAccount() {
        // Arrange
        CurrentUser ana = new CurrentUser("sub-ana", "ana@school.test", "Ana Pop");
        when(teacherAccountCommandService.findOrLinkTeacher(ana)).thenReturn(Optional.of(TeacherFixtures.ana(1L)));
        when(enrollmentRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(new PageImpl<>(
                List.of(EnrollmentFixtures.enrollment(9L, EnrollmentStatus.ACTIVE)), PageRequest.of(1, 5), 6));

        // Act
        PageResponse<EnrollmentResponse> result = service.searchTeaching(ana,
                new TeachingEnrollmentSearchRequest(1L, EnrollmentStatus.ACTIVE, 1, 5));

        // Assert
        assertThat(result.content()).extracting(EnrollmentResponse::id).containsExactly(9L);
        assertThat(result.page()).isEqualTo(1);
        assertThat(result.size()).isEqualTo(5);
        assertThat(result.totalElements()).isEqualTo(6);
        assertThat(result.totalPages()).isEqualTo(2);
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(enrollmentRepository).findAll(any(Specification.class), pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isEqualTo(1);
        assertThat(pageable.getValue().getPageSize()).isEqualTo(5);
        assertThat(pageable.getValue().getSort())
                .containsExactly(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void searchTeachingReturnsAnEmptyPageWithoutQueryingWhenTheAccountHasNoTeacherRecord() {
        // Arrange
        CurrentUser nobody = new CurrentUser("sub-x", "x@school.test", "X");
        when(teacherAccountCommandService.findOrLinkTeacher(nobody)).thenReturn(Optional.empty());

        // Act
        PageResponse<EnrollmentResponse> result = service.searchTeaching(nobody,
                new TeachingEnrollmentSearchRequest(null, null, 2, 5));

        // Assert
        assertThat(result).isEqualTo(new PageResponse<EnrollmentResponse>(List.of(), 2, 5, 0, 0));
        verify(enrollmentRepository, never()).findAll(any(Specification.class), any(Pageable.class));
    }
    @Test
    @SuppressWarnings("unchecked")
    void searchAllPagesEveryEnrollmentNewestFirst() {
        // Arrange
        when(enrollmentRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(new PageImpl<>(
                List.of(EnrollmentFixtures.enrollment(9L, EnrollmentStatus.COMPLETED)), PageRequest.of(0, 12), 1));

        // Act
        PageResponse<EnrollmentResponse> result = service.searchAll(
                new AdminEnrollmentSearchRequest(EnrollmentStatus.COMPLETED, null, null));

        // Assert
        assertThat(result.content()).extracting(EnrollmentResponse::id).containsExactly(9L);
        assertThat(result.totalElements()).isEqualTo(1);
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(enrollmentRepository).findAll(any(Specification.class), pageable.capture());
        assertThat(pageable.getValue().getPageSize()).isEqualTo(12);
        assertThat(pageable.getValue().getSort())
                .containsExactly(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));
        verify(teacherAccountCommandService, never()).findOrLinkTeacher(any());
    }
}

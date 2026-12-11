package ro.mycode.onlineschool.courses.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import ro.mycode.onlineschool.courses.CourseFixtures;
import ro.mycode.onlineschool.courses.dto.CourseResponse;
import ro.mycode.onlineschool.courses.dto.CourseSearchRequest;
import ro.mycode.onlineschool.courses.exceptions.CourseNotFoundException;
import ro.mycode.onlineschool.courses.model.Course;
import ro.mycode.onlineschool.courses.repository.CourseRepository;
import ro.mycode.onlineschool.enrollments.model.EnrollmentStatus;
import ro.mycode.onlineschool.enrollments.repository.ActiveSeatCount;
import ro.mycode.onlineschool.enrollments.repository.EnrollmentRepository;
import ro.mycode.onlineschool.enrollments.service.SeatRules;
import ro.mycode.onlineschool.system.PageResponse;
import ro.mycode.onlineschool.courses.dto.TeachingCourseSearchRequest;
import ro.mycode.onlineschool.teachers.TeacherFixtures;
import ro.mycode.onlineschool.teachers.service.TeacherAccountCommandService;
import ro.mycode.onlineschool.users.model.CurrentUser;

@ExtendWith(MockitoExtension.class)
class CourseQueryServiceTest {

    @Mock
    private CourseRepository courseRepository;

    @Mock
    private EnrollmentRepository enrollmentRepository;

    @Mock
    private TeacherAccountCommandService teacherAccountCommandService;

    private CourseQueryServiceImpl courseQueryService;

    @BeforeEach
    void setUp() {
        courseQueryService = new CourseQueryServiceImpl(courseRepository, new SeatRules(enrollmentRepository),
                teacherAccountCommandService);
    }

    @Test
    @SuppressWarnings("unchecked")
    void searchMapsPageAndBuildsPageableFromRequest() {
        // Arrange
        Page<Course> page = new PageImpl<>(List.of(CourseFixtures.spring(2L), CourseFixtures.java(1L)),
                PageRequest.of(1, 2), 5);
        when(courseRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(page);

        // Act
        PageResponse<CourseResponse> result = courseQueryService.search(
                new CourseSearchRequest(null, null, 1, 2, "price", "desc"));

        // Assert
        assertThat(result.content()).extracting(CourseResponse::title).containsExactly("Spring Boot", "Java F1");
        assertThat(result.page()).isEqualTo(1);
        assertThat(result.size()).isEqualTo(2);
        assertThat(result.totalElements()).isEqualTo(5);
        assertThat(result.totalPages()).isEqualTo(3);
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(courseRepository).findAll(any(Specification.class), pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isEqualTo(1);
        assertThat(pageable.getValue().getPageSize()).isEqualTo(2);
        assertThat(pageable.getValue().getSort())
                .containsExactly(Sort.Order.desc("price"), Sort.Order.asc("id"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void searchTeachingFiltersByTheTeacherOfTheAccountAndBuildsPageable() {
        // Arrange
        CurrentUser user = new CurrentUser("sub-ana", "ana@school.test", "Ana Pop");
        when(teacherAccountCommandService.findOrLinkTeacher(user)).thenReturn(Optional.of(TeacherFixtures.ana(1L)));
        when(courseRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(CourseFixtures.java(1L)), PageRequest.of(0, 12), 1));

        // Act
        PageResponse<CourseResponse> result = courseQueryService.searchTeaching(user,
                new TeachingCourseSearchRequest("java", null, null, "createdAt", "desc"));

        // Assert
        assertThat(result.content()).extracting(CourseResponse::title).containsExactly("Java F1");
        assertThat(result.totalElements()).isEqualTo(1);
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(courseRepository).findAll(any(Specification.class), pageable.capture());
        assertThat(pageable.getValue().getPageSize()).isEqualTo(12);
        assertThat(pageable.getValue().getSort())
                .containsExactly(Sort.Order.desc("createdAt"), Sort.Order.asc("id"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void searchTeachingReturnsAnEmptyPageWithoutQueryingCoursesWhenTheAccountHasNoRecord() {
        // Arrange
        CurrentUser user = new CurrentUser("sub-x", "x@school.test", "X");
        when(teacherAccountCommandService.findOrLinkTeacher(user)).thenReturn(Optional.empty());

        // Act
        PageResponse<CourseResponse> result = courseQueryService.searchTeaching(user,
                new TeachingCourseSearchRequest(null, 2, 5, "title", "asc"));

        // Assert
        assertThat(result).isEqualTo(new PageResponse<CourseResponse>(List.of(), 2, 5, 0, 0));
        verify(courseRepository, never()).findAll(any(Specification.class), any(Pageable.class));
    }

    @Test
    void findByIdSetsAvailableSeatsToCapacity() {
        // Arrange
        when(courseRepository.findById(1L)).thenReturn(Optional.of(CourseFixtures.java(1L)));

        // Act
        CourseResponse course = courseQueryService.findById(1L);

        // Assert
        assertThat(course).isEqualTo(CourseFixtures.javaResponse(1L));
        assertThat(course.availableSeats()).isEqualTo(course.capacity());
    }

    @Test
    void findByIdSubtractsTheActiveEnrollmentsFromTheSeats() {
        // Arrange
        when(courseRepository.findById(1L)).thenReturn(Optional.of(CourseFixtures.java(1L)));
        when(enrollmentRepository.countByCourseIdAndStatus(1L, EnrollmentStatus.ACTIVE)).thenReturn(2L);

        // Act
        CourseResponse course = courseQueryService.findById(1L);

        // Assert
        assertThat(course.capacity()).isEqualTo(5);
        assertThat(course.availableSeats()).isEqualTo(3);
    }

    @Test
    @SuppressWarnings("unchecked")
    void searchSubtractsTheActiveEnrollmentsPerCourseWithOneCountQuery() {
        // Arrange
        ActiveSeatCount javaActive = mock(ActiveSeatCount.class);
        when(javaActive.getCourseId()).thenReturn(1L);
        when(javaActive.getTotal()).thenReturn(5L);
        when(courseRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(CourseFixtures.java(1L), CourseFixtures.spring(2L)),
                        PageRequest.of(0, 12), 2));
        when(enrollmentRepository.countByCourseIdsAndStatus(List.of(1L, 2L), EnrollmentStatus.ACTIVE))
                .thenReturn(List.of(javaActive));

        // Act
        PageResponse<CourseResponse> result = courseQueryService.search(
                new CourseSearchRequest(null, null, null, null, null, null));

        // Assert
        assertThat(result.content()).extracting(CourseResponse::availableSeats).containsExactly(0, 10);
    }

    @Test
    @SuppressWarnings("unchecked")
    void searchOnAnEmptyPageSkipsTheCountQuery() {
        // Arrange
        when(courseRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 12), 0));

        // Act
        courseQueryService.search(new CourseSearchRequest(null, null, null, null, null, null));

        // Assert
        verify(enrollmentRepository, never()).countByCourseIdsAndStatus(any(), any());
    }

    @Test
    void findByIdThrowsWhenCourseIsMissing() {
        // Arrange
        when(courseRepository.findById(99L)).thenReturn(Optional.empty());

        // Act + Assert
        assertThatThrownBy(() -> courseQueryService.findById(99L))
                .isInstanceOf(CourseNotFoundException.class)
                .hasMessage("Course with id 99 was not found");
    }
}

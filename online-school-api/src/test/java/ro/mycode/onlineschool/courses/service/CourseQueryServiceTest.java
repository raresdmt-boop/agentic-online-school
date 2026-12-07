package ro.mycode.onlineschool.courses.service;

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
import ro.mycode.onlineschool.courses.CourseFixtures;
import ro.mycode.onlineschool.courses.dto.CourseResponse;
import ro.mycode.onlineschool.courses.exceptions.CourseNotFoundException;
import ro.mycode.onlineschool.courses.repository.CourseRepository;

@ExtendWith(MockitoExtension.class)
class CourseQueryServiceTest {

    @Mock
    private CourseRepository courseRepository;

    @InjectMocks
    private CourseQueryServiceImpl courseQueryService;

    @Test
    void findAllMapsCoursesKeepingRepositoryOrder() {
        // Arrange
        when(courseRepository.findAllByOrderByTitleAscIdAsc())
                .thenReturn(List.of(CourseFixtures.java(1L), CourseFixtures.spring(2L)));

        // Act
        List<CourseResponse> courses = courseQueryService.findAll();

        // Assert
        assertThat(courses).extracting(CourseResponse::title).containsExactly("Java F1", "Spring Boot");
    }

    @Test
    void findAllReturnsEmptyListWhenThereAreNoCourses() {
        // Arrange
        when(courseRepository.findAllByOrderByTitleAscIdAsc()).thenReturn(List.of());

        // Act + Assert
        assertThat(courseQueryService.findAll()).isEmpty();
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
    void findByIdThrowsWhenCourseIsMissing() {
        // Arrange
        when(courseRepository.findById(99L)).thenReturn(Optional.empty());

        // Act + Assert
        assertThatThrownBy(() -> courseQueryService.findById(99L))
                .isInstanceOf(CourseNotFoundException.class)
                .hasMessage("Course with id 99 was not found");
    }
}

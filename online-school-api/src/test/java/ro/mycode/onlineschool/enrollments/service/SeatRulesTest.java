package ro.mycode.onlineschool.enrollments.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ro.mycode.onlineschool.courses.CourseFixtures;
import ro.mycode.onlineschool.courses.exceptions.CourseCapacityBelowEnrollmentsException;
import ro.mycode.onlineschool.courses.model.Course;
import ro.mycode.onlineschool.enrollments.exceptions.CourseFullException;
import ro.mycode.onlineschool.enrollments.model.EnrollmentStatus;
import ro.mycode.onlineschool.enrollments.repository.ActiveSeatCount;
import ro.mycode.onlineschool.enrollments.repository.EnrollmentRepository;

@ExtendWith(MockitoExtension.class)
@DisplayName("SeatRules")
class SeatRulesTest {

    @Mock
    private EnrollmentRepository enrollmentRepository;

    private SeatRules seatRules;

    @BeforeEach
    void setUp() {
        seatRules = new SeatRules(enrollmentRepository);
    }

    @Test
    @DisplayName("a seat is taken only by an ACTIVE enrollment")
    void countsOnlyActiveEnrollments() {
        when(enrollmentRepository.countByCourseIdAndStatus(1L, EnrollmentStatus.ACTIVE)).thenReturn(3L);

        assertThat(seatRules.taken(1L)).isEqualTo(3L);
    }

    @Test
    @DisplayName("takenByCourse maps ids to ACTIVE totals and skips the query for no ids")
    void takenByCourse() {
        when(enrollmentRepository.countByCourseIdsAndStatus(List.of(1L, 2L), EnrollmentStatus.ACTIVE))
                .thenReturn(List.of(seatCount(1L, 4L)));

        assertThat(seatRules.takenByCourse(List.of(1L, 2L))).containsExactly(Map.entry(1L, 4L));
        assertThat(seatRules.takenByCourse(List.of())).isEmpty();
        verify(enrollmentRepository, never()).countByCourseIdsAndStatus(List.of(), EnrollmentStatus.ACTIVE);
    }

    @Test
    @DisplayName("available seats never go below zero")
    void availableIsFlooredAtZero() {
        assertThat(SeatRules.available(5, 2)).isEqualTo(3);
        assertThat(SeatRules.available(5, 5)).isZero();
        assertThat(SeatRules.available(5, 7)).isZero();
    }

    @Test
    @DisplayName("requireFreeSeat throws CourseFullException when taken equals capacity")
    void fullCourseThrows() {
        Course course = CourseFixtures.java(1L);
        when(enrollmentRepository.countByCourseIdAndStatus(1L, EnrollmentStatus.ACTIVE))
                .thenReturn((long) course.getCapacity());

        assertThatThrownBy(() -> seatRules.requireFreeSeat(course)).isInstanceOf(CourseFullException.class);
    }

    @Test
    @DisplayName("requireFreeSeat passes when one seat is left")
    void lastSeatIsFree() {
        Course course = CourseFixtures.java(1L);
        when(enrollmentRepository.countByCourseIdAndStatus(1L, EnrollmentStatus.ACTIVE))
                .thenReturn(course.getCapacity() - 1L);

        assertThatCode(() -> seatRules.requireFreeSeat(course)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("capacity below the taken seats throws, equal capacity is allowed")
    void capacityBelowTakenThrows() {
        Course course = CourseFixtures.java(1L);
        when(enrollmentRepository.countByCourseIdAndStatus(1L, EnrollmentStatus.ACTIVE)).thenReturn(3L);

        assertThat(seatRules.requireCapacityCoversTaken(course, 3)).isEqualTo(3L);
        assertThatThrownBy(() -> seatRules.requireCapacityCoversTaken(course, 2))
                .isInstanceOf(CourseCapacityBelowEnrollmentsException.class);
    }

    private static ActiveSeatCount seatCount(Long courseId, Long total) {
        return new ActiveSeatCount() {
            @Override
            public Long getCourseId() {
                return courseId;
            }

            @Override
            public Long getTotal() {
                return total;
            }
        };
    }
}

package ro.mycode.onlineschool.enrollments.service;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ro.mycode.onlineschool.courses.exceptions.CourseCapacityBelowEnrollmentsException;
import ro.mycode.onlineschool.courses.model.Course;
import ro.mycode.onlineschool.enrollments.exceptions.CourseFullException;
import ro.mycode.onlineschool.enrollments.model.EnrollmentStatus;
import ro.mycode.onlineschool.enrollments.repository.ActiveSeatCount;
import ro.mycode.onlineschool.enrollments.repository.EnrollmentRepository;

/**
 * The only place that decides which seats of a course are taken: a seat is taken by an {@code ACTIVE}
 * enrollment (FEATURES.md, F4). Enrolling, the available seats shown on a course and the capacity check on
 * {@code PUT /api/courses/{id}} all ask here.
 */
@Component
@RequiredArgsConstructor
public class SeatRules {

    private static final EnrollmentStatus SEAT_TAKING = EnrollmentStatus.ACTIVE;

    private final EnrollmentRepository enrollmentRepository;

    public static int available(int capacity, long taken) {
        return (int) Math.max(0, capacity - taken);
    }

    public long taken(Long courseId) {
        return enrollmentRepository.countByCourseIdAndStatus(courseId, SEAT_TAKING);
    }

    public Map<Long, Long> takenByCourse(Collection<Long> courseIds) {
        if (courseIds.isEmpty()) {
            return Map.of();
        }
        List<ActiveSeatCount> counts = enrollmentRepository.countByCourseIdsAndStatus(courseIds, SEAT_TAKING);
        return counts.stream().collect(Collectors.toMap(ActiveSeatCount::getCourseId, ActiveSeatCount::getTotal));
    }

    public void requireFreeSeat(Course course) {
        if (taken(course.getId()) >= course.getCapacity()) {
            throw new CourseFullException(course.getTitle());
        }
    }

    /** Returns the number of taken seats, so the caller does not count them again. */
    public long requireCapacityCoversTaken(Course course, int newCapacity) {
        long taken = taken(course.getId());
        if (newCapacity < taken) {
            throw new CourseCapacityBelowEnrollmentsException(newCapacity, taken);
        }
        return taken;
    }
}

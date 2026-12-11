package ro.mycode.onlineschool.courses.exceptions;

import ro.mycode.onlineschool.system.exceptions.ConflictException;

public class CourseCapacityBelowEnrollmentsException extends ConflictException {

    public CourseCapacityBelowEnrollmentsException(int capacity, long activeEnrollments) {
        super("Capacity " + capacity + " is below the " + activeEnrollments + " active enrollments of the course");
    }
}

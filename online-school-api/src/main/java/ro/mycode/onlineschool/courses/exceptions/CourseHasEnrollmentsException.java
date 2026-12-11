package ro.mycode.onlineschool.courses.exceptions;

import ro.mycode.onlineschool.system.exceptions.ConflictException;

public class CourseHasEnrollmentsException extends ConflictException {

    public CourseHasEnrollmentsException(Long id) {
        super("Course with id " + id + " has enrollments and cannot be deleted");
    }
}

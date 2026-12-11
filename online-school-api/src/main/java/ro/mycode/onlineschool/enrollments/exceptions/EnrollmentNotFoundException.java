package ro.mycode.onlineschool.enrollments.exceptions;

import ro.mycode.onlineschool.system.exceptions.NotFoundException;

public class EnrollmentNotFoundException extends NotFoundException {

    public EnrollmentNotFoundException(Long id) {
        super("Enrollment with id " + id + " was not found");
    }
}

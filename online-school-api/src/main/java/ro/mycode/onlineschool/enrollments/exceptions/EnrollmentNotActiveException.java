package ro.mycode.onlineschool.enrollments.exceptions;

import ro.mycode.onlineschool.enrollments.model.EnrollmentStatus;
import ro.mycode.onlineschool.system.exceptions.ConflictException;

public class EnrollmentNotActiveException extends ConflictException {

    public EnrollmentNotActiveException(Long id, EnrollmentStatus status) {
        super("Enrollment " + id + " is " + status + ", only an ACTIVE enrollment can change status");
    }
}

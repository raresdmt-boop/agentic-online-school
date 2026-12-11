package ro.mycode.onlineschool.enrollments.exceptions;

import ro.mycode.onlineschool.system.exceptions.ConflictException;

public class AlreadyEnrolledException extends ConflictException {

    public AlreadyEnrolledException(String title) {
        super("You already have an active enrollment in course '" + title + "'");
    }
}

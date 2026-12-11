package ro.mycode.onlineschool.enrollments.exceptions;

import ro.mycode.onlineschool.system.exceptions.ConflictException;

public class CourseFullException extends ConflictException {

    public CourseFullException(String title) {
        super("Course '" + title + "' is full");
    }
}

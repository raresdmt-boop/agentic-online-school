package ro.mycode.onlineschool.courses.exceptions;

import ro.mycode.onlineschool.system.exceptions.ConflictException;

public class CourseAlreadyExistsException extends ConflictException {

    public CourseAlreadyExistsException(String title) {
        super("Course with title '" + title + "' already exists");
    }
}

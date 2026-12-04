package ro.mycode.onlineschool.courses.exceptions;

import ro.mycode.onlineschool.system.exceptions.NotFoundException;

public class CourseNotFoundException extends NotFoundException {

    public CourseNotFoundException(Long id) {
        super("Course with id " + id + " was not found");
    }
}

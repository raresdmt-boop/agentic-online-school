package ro.mycode.onlineschool.courses.exceptions;

import ro.mycode.onlineschool.system.exceptions.ForbiddenException;

public class CourseNotOwnedException extends ForbiddenException {

    public CourseNotOwnedException() {
        super("You can only modify your own courses");
    }
}

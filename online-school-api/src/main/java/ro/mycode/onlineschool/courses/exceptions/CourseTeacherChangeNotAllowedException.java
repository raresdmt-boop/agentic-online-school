package ro.mycode.onlineschool.courses.exceptions;

import ro.mycode.onlineschool.system.exceptions.ForbiddenException;

public class CourseTeacherChangeNotAllowedException extends ForbiddenException {

    public CourseTeacherChangeNotAllowedException() {
        super("A teacher cannot change the teacher of a course");
    }
}

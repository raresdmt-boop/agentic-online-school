package ro.mycode.onlineschool.teachers.exceptions;

import ro.mycode.onlineschool.system.exceptions.ConflictException;

public class TeacherHasCoursesException extends ConflictException {

    public TeacherHasCoursesException(Long id) {
        super("Teacher with id " + id + " has courses and cannot be deleted");
    }
}

package ro.mycode.onlineschool.teachers.exceptions;

import ro.mycode.onlineschool.system.exceptions.ConflictException;

public class TeacherAlreadyExistsException extends ConflictException {

    public TeacherAlreadyExistsException(String email) {
        super("Teacher with email '" + email + "' already exists");
    }
}

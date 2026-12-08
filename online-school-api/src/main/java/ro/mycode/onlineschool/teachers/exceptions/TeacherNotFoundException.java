package ro.mycode.onlineschool.teachers.exceptions;

import ro.mycode.onlineschool.system.exceptions.NotFoundException;

public class TeacherNotFoundException extends NotFoundException {

    public TeacherNotFoundException(Long id) {
        super("Teacher with id " + id + " was not found");
    }
}

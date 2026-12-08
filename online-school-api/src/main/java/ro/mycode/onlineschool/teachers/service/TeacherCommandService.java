package ro.mycode.onlineschool.teachers.service;

import ro.mycode.onlineschool.teachers.dto.TeacherRequest;
import ro.mycode.onlineschool.teachers.dto.TeacherResponse;

public interface TeacherCommandService {

    TeacherResponse create(TeacherRequest request);

    TeacherResponse update(Long id, TeacherRequest request);

    void delete(Long id);
}

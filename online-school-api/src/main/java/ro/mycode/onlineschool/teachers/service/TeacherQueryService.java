package ro.mycode.onlineschool.teachers.service;

import java.util.List;
import ro.mycode.onlineschool.teachers.dto.TeacherResponse;

public interface TeacherQueryService {

    List<TeacherResponse> findAll();

    TeacherResponse findById(Long id);
}

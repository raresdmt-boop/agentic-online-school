package ro.mycode.onlineschool.courses.service;

import java.util.List;
import ro.mycode.onlineschool.courses.dto.CourseResponse;

public interface CourseQueryService {

    List<CourseResponse> findAll();

    CourseResponse findById(Long id);
}

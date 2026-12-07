package ro.mycode.onlineschool.courses.service;

import ro.mycode.onlineschool.courses.dto.CourseRequest;
import ro.mycode.onlineschool.courses.dto.CourseResponse;

public interface CourseCommandService {

    CourseResponse create(CourseRequest request);

    CourseResponse update(Long id, CourseRequest request);

    void delete(Long id);
}

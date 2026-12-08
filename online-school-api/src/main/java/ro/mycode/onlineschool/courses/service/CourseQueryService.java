package ro.mycode.onlineschool.courses.service;

import ro.mycode.onlineschool.courses.dto.CourseResponse;
import ro.mycode.onlineschool.courses.dto.CourseSearchRequest;
import ro.mycode.onlineschool.system.PageResponse;

public interface CourseQueryService {

    PageResponse<CourseResponse> search(CourseSearchRequest request);

    CourseResponse findById(Long id);
}

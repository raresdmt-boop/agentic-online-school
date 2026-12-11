package ro.mycode.onlineschool.courses.service;

import ro.mycode.onlineschool.courses.dto.CourseResponse;
import ro.mycode.onlineschool.courses.dto.CourseSearchRequest;
import ro.mycode.onlineschool.courses.dto.TeachingCourseSearchRequest;
import ro.mycode.onlineschool.system.PageResponse;
import ro.mycode.onlineschool.users.model.CurrentUser;

public interface CourseQueryService {

    PageResponse<CourseResponse> search(CourseSearchRequest request);

    /** Courses of the teacher bound to the calling account; an empty page when the account has no record. */
    PageResponse<CourseResponse> searchTeaching(CurrentUser user, TeachingCourseSearchRequest request);

    CourseResponse findById(Long id);
}

package ro.mycode.onlineschool.courses.service;

import ro.mycode.onlineschool.courses.dto.CourseRequest;
import ro.mycode.onlineschool.courses.dto.CourseResponse;
import ro.mycode.onlineschool.users.model.CurrentUser;

public interface CourseCommandService {

    CourseResponse create(CourseRequest request);

    CourseResponse update(Long id, CourseRequest request);

    /** Update by a teacher: only a course of the teacher bound to the account, without changing the teacher. */
    CourseResponse updateOwn(Long id, CourseRequest request, CurrentUser user);

    void delete(Long id);
}

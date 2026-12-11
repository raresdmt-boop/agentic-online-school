package ro.mycode.onlineschool.enrollments.service;

import java.util.List;
import ro.mycode.onlineschool.enrollments.dto.AdminEnrollmentSearchRequest;
import ro.mycode.onlineschool.enrollments.dto.EnrollmentResponse;
import ro.mycode.onlineschool.enrollments.dto.TeachingEnrollmentSearchRequest;
import ro.mycode.onlineschool.system.PageResponse;
import ro.mycode.onlineschool.users.model.CurrentUser;

public interface EnrollmentQueryService {

    List<EnrollmentResponse> findMine(CurrentUser student);

    EnrollmentResponse findMineById(CurrentUser student, Long enrollmentId);

    PageResponse<EnrollmentResponse> searchTeaching(CurrentUser teacher, TeachingEnrollmentSearchRequest request);

    PageResponse<EnrollmentResponse> searchAll(AdminEnrollmentSearchRequest request);
}

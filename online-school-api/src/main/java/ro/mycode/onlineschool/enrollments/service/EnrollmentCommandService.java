package ro.mycode.onlineschool.enrollments.service;

import ro.mycode.onlineschool.enrollments.dto.EnrollmentResponse;
import ro.mycode.onlineschool.users.model.CurrentUser;

public interface EnrollmentCommandService {

    EnrollmentResponse enroll(CurrentUser student, Long courseId);

    EnrollmentResponse cancel(CurrentUser student, Long enrollmentId);

    EnrollmentResponse complete(CurrentUser teacher, Long enrollmentId);
}

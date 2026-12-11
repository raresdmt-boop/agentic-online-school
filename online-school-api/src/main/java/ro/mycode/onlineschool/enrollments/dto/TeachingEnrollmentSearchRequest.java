package ro.mycode.onlineschool.enrollments.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import ro.mycode.onlineschool.enrollments.model.EnrollmentStatus;

public record TeachingEnrollmentSearchRequest(
        Long courseId,
        EnrollmentStatus status,
        @Min(0) Integer page,
        @Min(1) @Max(50) Integer size) {

    public TeachingEnrollmentSearchRequest {
        page = page == null ? 0 : page;
        size = size == null ? 12 : size;
    }
}

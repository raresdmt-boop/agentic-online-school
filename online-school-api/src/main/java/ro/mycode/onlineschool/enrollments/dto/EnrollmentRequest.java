package ro.mycode.onlineschool.enrollments.dto;

import jakarta.validation.constraints.NotNull;

public record EnrollmentRequest(@NotNull(message = "must not be null") Long courseId) {
}

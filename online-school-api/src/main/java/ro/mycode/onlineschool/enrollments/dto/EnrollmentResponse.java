package ro.mycode.onlineschool.enrollments.dto;

import java.math.BigDecimal;
import java.time.Instant;
import ro.mycode.onlineschool.enrollments.model.EnrollmentStatus;

public record EnrollmentResponse(
        Long id,
        EnrollmentStatus status,
        BigDecimal pricePaid,
        Instant createdAt,
        String studentEmail,
        String studentName,
        Long courseId,
        String courseTitle) {
}

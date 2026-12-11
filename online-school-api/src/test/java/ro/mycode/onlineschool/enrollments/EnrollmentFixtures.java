package ro.mycode.onlineschool.enrollments;

import java.math.BigDecimal;
import java.time.Instant;
import ro.mycode.onlineschool.courses.CourseFixtures;
import ro.mycode.onlineschool.enrollments.dto.EnrollmentResponse;
import ro.mycode.onlineschool.enrollments.model.Enrollment;
import ro.mycode.onlineschool.enrollments.model.EnrollmentStatus;
import ro.mycode.onlineschool.users.model.CurrentUser;

public final class EnrollmentFixtures {

    public static final Instant CREATED_AT = Instant.parse("2026-02-01T09:30:00Z");
    public static final CurrentUser STUDENT = new CurrentUser("sub-student", "student@school.test", "Student One");

    private EnrollmentFixtures() {
    }

    public static Enrollment enrollment(Long id, EnrollmentStatus status) {
        return Enrollment.builder()
                .id(id)
                .studentId(STUDENT.id())
                .studentEmail(STUDENT.email())
                .studentName(STUDENT.fullName())
                .course(CourseFixtures.java(1L))
                .status(status)
                .pricePaid(new BigDecimal("100.00"))
                .createdAt(CREATED_AT)
                .build();
    }

    public static EnrollmentResponse response(Long id, EnrollmentStatus status) {
        return new EnrollmentResponse(id, status, new BigDecimal("100.00"), CREATED_AT, STUDENT.email(),
                STUDENT.fullName(), 1L, "Java F1");
    }
}

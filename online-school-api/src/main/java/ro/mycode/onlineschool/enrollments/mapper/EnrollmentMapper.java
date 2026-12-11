package ro.mycode.onlineschool.enrollments.mapper;

import ro.mycode.onlineschool.courses.model.Course;
import ro.mycode.onlineschool.enrollments.dto.EnrollmentResponse;
import ro.mycode.onlineschool.enrollments.model.Enrollment;
import ro.mycode.onlineschool.enrollments.model.EnrollmentStatus;
import ro.mycode.onlineschool.users.model.CurrentUser;

public final class EnrollmentMapper {

    private EnrollmentMapper() {
    }

    public static Enrollment toEntity(CurrentUser student, Course course) {
        return Enrollment.builder()
                .studentId(student.id())
                .studentEmail(student.email())
                .studentName(student.fullName())
                .course(course)
                .status(EnrollmentStatus.ACTIVE)
                .pricePaid(course.getPrice())
                .build();
    }

    public static EnrollmentResponse toResponse(Enrollment enrollment) {
        return new EnrollmentResponse(
                enrollment.getId(),
                enrollment.getStatus(),
                enrollment.getPricePaid(),
                enrollment.getCreatedAt(),
                enrollment.getStudentEmail(),
                enrollment.getStudentName(),
                enrollment.getCourse().getId(),
                enrollment.getCourse().getTitle());
    }
}

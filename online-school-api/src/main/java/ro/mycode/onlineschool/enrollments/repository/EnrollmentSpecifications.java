package ro.mycode.onlineschool.enrollments.repository;

import org.springframework.data.jpa.domain.Specification;
import ro.mycode.onlineschool.enrollments.model.Enrollment;
import ro.mycode.onlineschool.enrollments.model.EnrollmentStatus;

public final class EnrollmentSpecifications {

    private EnrollmentSpecifications() {
    }

    public static Specification<Enrollment> inCoursesOfTeacher(Long teacherId) {
        return (root, query, builder) -> builder.equal(root.get("course").get("teacher").get("id"), teacherId);
    }

    public static Specification<Enrollment> hasCourse(Long courseId) {
        return (root, query, builder) -> courseId == null
                ? null
                : builder.equal(root.get("course").get("id"), courseId);
    }

    public static Specification<Enrollment> hasStatus(EnrollmentStatus status) {
        return (root, query, builder) -> status == null
                ? null
                : builder.equal(root.get("status"), status);
    }
}

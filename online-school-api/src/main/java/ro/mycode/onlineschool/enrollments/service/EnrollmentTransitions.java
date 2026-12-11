package ro.mycode.onlineschool.enrollments.service;

import ro.mycode.onlineschool.enrollments.exceptions.EnrollmentNotActiveException;
import ro.mycode.onlineschool.enrollments.model.Enrollment;
import ro.mycode.onlineschool.enrollments.model.EnrollmentStatus;

public final class EnrollmentTransitions {

    private EnrollmentTransitions() {
    }

    public static void cancel(Enrollment enrollment) {
        requireActive(enrollment);
        enrollment.setStatus(EnrollmentStatus.CANCELLED);
    }

    public static void complete(Enrollment enrollment) {
        requireActive(enrollment);
        enrollment.setStatus(EnrollmentStatus.COMPLETED);
    }

    private static void requireActive(Enrollment enrollment) {
        if (enrollment.getStatus() != EnrollmentStatus.ACTIVE) {
            throw new EnrollmentNotActiveException(enrollment.getId(), enrollment.getStatus());
        }
    }
}

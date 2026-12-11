package ro.mycode.onlineschool.enrollments.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.mycode.onlineschool.courses.exceptions.CourseNotFoundException;
import ro.mycode.onlineschool.courses.model.Course;
import ro.mycode.onlineschool.courses.repository.CourseRepository;
import ro.mycode.onlineschool.enrollments.dto.EnrollmentResponse;
import ro.mycode.onlineschool.enrollments.exceptions.AlreadyEnrolledException;
import ro.mycode.onlineschool.enrollments.exceptions.CourseFullException;
import ro.mycode.onlineschool.enrollments.exceptions.EnrollmentNotFoundException;
import ro.mycode.onlineschool.enrollments.mapper.EnrollmentMapper;
import ro.mycode.onlineschool.enrollments.model.Enrollment;
import ro.mycode.onlineschool.enrollments.model.EnrollmentStatus;
import ro.mycode.onlineschool.enrollments.repository.EnrollmentRepository;
import ro.mycode.onlineschool.users.model.CurrentUser;

@Service
@RequiredArgsConstructor
@Transactional
public class EnrollmentCommandServiceImpl implements EnrollmentCommandService {

    private final EnrollmentRepository enrollmentRepository;
    private final CourseRepository courseRepository;

    @Override
    public EnrollmentResponse enroll(CurrentUser student, Long courseId) {
        Course course = courseRepository.findByIdForUpdate(courseId)
                .orElseThrow(() -> new CourseNotFoundException(courseId));
        if (enrollmentRepository.existsByStudentIdAndCourseIdAndStatus(student.id(), courseId,
                EnrollmentStatus.ACTIVE)) {
            throw new AlreadyEnrolledException(course.getTitle());
        }
        long taken = enrollmentRepository.countByCourseIdAndStatus(courseId, EnrollmentStatus.ACTIVE);
        if (taken >= course.getCapacity()) {
            throw new CourseFullException(course.getTitle());
        }
        Enrollment saved = enrollmentRepository.save(EnrollmentMapper.toEntity(student, course));
        return EnrollmentMapper.toResponse(saved);
    }

    @Override
    public EnrollmentResponse cancel(CurrentUser student, Long enrollmentId) {
        Enrollment enrollment = enrollmentRepository.findByIdAndStudentIdForUpdate(enrollmentId, student.id())
                .orElseThrow(() -> new EnrollmentNotFoundException(enrollmentId));
        EnrollmentTransitions.cancel(enrollment);
        return EnrollmentMapper.toResponse(enrollmentRepository.save(enrollment));
    }
}

package ro.mycode.onlineschool.enrollments.service;

import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.mycode.onlineschool.enrollments.dto.AdminEnrollmentSearchRequest;
import ro.mycode.onlineschool.enrollments.dto.EnrollmentResponse;
import ro.mycode.onlineschool.enrollments.dto.TeachingEnrollmentSearchRequest;
import ro.mycode.onlineschool.enrollments.exceptions.EnrollmentNotFoundException;
import ro.mycode.onlineschool.enrollments.mapper.EnrollmentMapper;
import ro.mycode.onlineschool.enrollments.model.Enrollment;
import ro.mycode.onlineschool.enrollments.repository.EnrollmentRepository;
import ro.mycode.onlineschool.enrollments.repository.EnrollmentSpecifications;
import ro.mycode.onlineschool.system.PageResponse;
import ro.mycode.onlineschool.teachers.model.Teacher;
import ro.mycode.onlineschool.teachers.service.TeacherAccountCommandService;
import ro.mycode.onlineschool.users.model.CurrentUser;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EnrollmentQueryServiceImpl implements EnrollmentQueryService {

    private final EnrollmentRepository enrollmentRepository;
    private final TeacherAccountCommandService teacherAccountCommandService;

    @Override
    public List<EnrollmentResponse> findMine(CurrentUser student) {
        return enrollmentRepository.findAllByStudentIdOrderByCreatedAtDescIdDesc(student.id()).stream()
                .map(EnrollmentMapper::toResponse)
                .toList();
    }

    @Override
    public EnrollmentResponse findMineById(CurrentUser student, Long enrollmentId) {
        return enrollmentRepository.findByIdAndStudentId(enrollmentId, student.id())
                .map(EnrollmentMapper::toResponse)
                .orElseThrow(() -> new EnrollmentNotFoundException(enrollmentId));
    }

    @Override
    public PageResponse<EnrollmentResponse> searchTeaching(CurrentUser teacher,
            TeachingEnrollmentSearchRequest request) {
        return teacherAccountCommandService.findOrLinkTeacher(teacher)
                .map(Teacher::getId)
                .map(teacherId -> page(Specification
                        .where(EnrollmentSpecifications.inCoursesOfTeacher(teacherId))
                        .and(EnrollmentSpecifications.hasCourse(request.courseId()))
                        .and(EnrollmentSpecifications.hasStatus(request.status())), request.page(), request.size()))
                .orElseGet(() -> new PageResponse<>(List.of(), request.page(), request.size(), 0, 0));
    }

    @Override
    public PageResponse<EnrollmentResponse> searchAll(AdminEnrollmentSearchRequest request) {
        return page(Specification.where(EnrollmentSpecifications.hasStatus(request.status())), request.page(),
                request.size());
    }

    private PageResponse<EnrollmentResponse> page(Specification<Enrollment> specification, int page, int size) {
        Sort sort = Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "id"));
        Pageable pageable = PageRequest.of(page, size, sort);
        Page<EnrollmentResponse> result = enrollmentRepository.findAll(specification, pageable)
                .map(EnrollmentMapper::toResponse);
        return PageResponse.from(result);
    }
}

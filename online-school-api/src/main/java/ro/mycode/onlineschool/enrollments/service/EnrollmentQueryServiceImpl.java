package ro.mycode.onlineschool.enrollments.service;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.mycode.onlineschool.enrollments.dto.EnrollmentResponse;
import ro.mycode.onlineschool.enrollments.exceptions.EnrollmentNotFoundException;
import ro.mycode.onlineschool.enrollments.mapper.EnrollmentMapper;
import ro.mycode.onlineschool.enrollments.repository.EnrollmentRepository;
import ro.mycode.onlineschool.users.model.CurrentUser;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EnrollmentQueryServiceImpl implements EnrollmentQueryService {

    private final EnrollmentRepository enrollmentRepository;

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
}

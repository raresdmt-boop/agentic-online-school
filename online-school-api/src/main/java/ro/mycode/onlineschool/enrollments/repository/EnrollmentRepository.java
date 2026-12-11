package ro.mycode.onlineschool.enrollments.repository;

import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ro.mycode.onlineschool.enrollments.model.Enrollment;
import ro.mycode.onlineschool.enrollments.model.EnrollmentStatus;

public interface EnrollmentRepository extends JpaRepository<Enrollment, Long>, JpaSpecificationExecutor<Enrollment> {

    @Override
    @EntityGraph(attributePaths = "course")
    Page<Enrollment> findAll(Specification<Enrollment> specification, Pageable pageable);

    long countByCourseIdAndStatus(Long courseId, EnrollmentStatus status);

    boolean existsByCourseId(Long courseId);

    boolean existsByStudentIdAndCourseIdAndStatus(String studentId, Long courseId, EnrollmentStatus status);

    @Query("select e.course.id as courseId, count(e) as total from Enrollment e "
            + "where e.course.id in :courseIds and e.status = :status group by e.course.id")
    List<ActiveSeatCount> countByCourseIdsAndStatus(@Param("courseIds") Collection<Long> courseIds,
            @Param("status") EnrollmentStatus status);

    @EntityGraph(attributePaths = "course")
    List<Enrollment> findAllByStudentIdOrderByCreatedAtDescIdDesc(String studentId);

    @EntityGraph(attributePaths = "course")
    Optional<Enrollment> findByIdAndStudentId(Long id, String studentId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Enrollment e join fetch e.course where e.id = :id and e.studentId = :studentId")
    Optional<Enrollment> findByIdAndStudentIdForUpdate(@Param("id") Long id, @Param("studentId") String studentId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Enrollment e join fetch e.course where e.id = :id")
    Optional<Enrollment> findByIdForUpdate(@Param("id") Long id);
}

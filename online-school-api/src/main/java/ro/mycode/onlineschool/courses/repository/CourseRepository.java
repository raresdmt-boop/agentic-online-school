package ro.mycode.onlineschool.courses.repository;

import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import ro.mycode.onlineschool.courses.model.Course;

public interface CourseRepository extends JpaRepository<Course, Long>, JpaSpecificationExecutor<Course> {

    @Override
    @EntityGraph(attributePaths = "teacher")
    Page<Course> findAll(Specification<Course> specification, Pageable pageable);

    @Override
    @EntityGraph(attributePaths = "teacher")
    Optional<Course> findById(Long id);

    boolean existsByTitle(String title);

    boolean existsByTitleAndIdNot(String title, Long id);

    boolean existsByTeacherId(Long teacherId);
}

package ro.mycode.onlineschool.courses.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import ro.mycode.onlineschool.courses.model.Course;

public interface CourseRepository extends JpaRepository<Course, Long> {

    List<Course> findAllByOrderByTitleAscIdAsc();

    boolean existsByTitle(String title);

    boolean existsByTitleAndIdNot(String title, Long id);
}

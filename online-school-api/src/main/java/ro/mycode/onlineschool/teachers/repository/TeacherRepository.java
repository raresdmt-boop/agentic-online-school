package ro.mycode.onlineschool.teachers.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import ro.mycode.onlineschool.teachers.model.Teacher;

public interface TeacherRepository extends JpaRepository<Teacher, Long> {

    List<Teacher> findAllByOrderByFullNameAscIdAsc();

    Optional<Teacher> findByAccountId(String accountId);

    Optional<Teacher> findByEmailIgnoreCaseAndAccountIdIsNull(String email);

    boolean existsByEmail(String email);

    boolean existsByEmailAndIdNot(String email, Long id);
}

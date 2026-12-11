package ro.mycode.onlineschool.teachers.service;

import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import ro.mycode.onlineschool.teachers.model.Teacher;
import ro.mycode.onlineschool.teachers.repository.TeacherRepository;
import ro.mycode.onlineschool.users.model.CurrentUser;

@Service
@RequiredArgsConstructor
public class TeacherAccountCommandServiceImpl implements TeacherAccountCommandService {

    private final TeacherRepository teacherRepository;

    // Own transaction: the link must survive when the caller's request is then rejected (403, 409).
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Optional<Teacher> findOrLinkTeacher(CurrentUser user) {
        Optional<Teacher> linked = teacherRepository.findByAccountId(user.id());
        if (linked.isPresent() || user.email() == null || user.email().isBlank()) {
            return linked;
        }
        Optional<Teacher> byEmail = teacherRepository.findByEmailIgnoreCaseAndAccountIdIsNull(user.email());
        byEmail.ifPresent(teacher -> teacher.setAccountId(user.id()));
        return byEmail.map(teacherRepository::save);
    }
}

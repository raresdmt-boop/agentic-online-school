package ro.mycode.onlineschool.teachers.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.mycode.onlineschool.courses.repository.CourseRepository;
import ro.mycode.onlineschool.teachers.dto.TeacherRequest;
import ro.mycode.onlineschool.teachers.dto.TeacherResponse;
import ro.mycode.onlineschool.teachers.exceptions.TeacherAlreadyExistsException;
import ro.mycode.onlineschool.teachers.exceptions.TeacherHasCoursesException;
import ro.mycode.onlineschool.teachers.exceptions.TeacherNotFoundException;
import ro.mycode.onlineschool.teachers.mapper.TeacherMapper;
import ro.mycode.onlineschool.teachers.model.Teacher;
import ro.mycode.onlineschool.teachers.repository.TeacherRepository;

@Service
@RequiredArgsConstructor
@Transactional
public class TeacherCommandServiceImpl implements TeacherCommandService {

    private final TeacherRepository teacherRepository;
    private final CourseRepository courseRepository;

    @Override
    public TeacherResponse create(TeacherRequest request) {
        if (teacherRepository.existsByEmail(request.email())) {
            throw new TeacherAlreadyExistsException(request.email());
        }
        Teacher saved = teacherRepository.save(TeacherMapper.toEntity(request));
        return TeacherMapper.toResponse(saved);
    }

    @Override
    public TeacherResponse update(Long id, TeacherRequest request) {
        Teacher teacher = teacherRepository.findById(id)
                .orElseThrow(() -> new TeacherNotFoundException(id));
        if (teacherRepository.existsByEmailAndIdNot(request.email(), id)) {
            throw new TeacherAlreadyExistsException(request.email());
        }
        TeacherMapper.copyToEntity(request, teacher);
        return TeacherMapper.toResponse(teacherRepository.save(teacher));
    }

    @Override
    public void delete(Long id) {
        Teacher teacher = teacherRepository.findById(id)
                .orElseThrow(() -> new TeacherNotFoundException(id));
        if (courseRepository.existsByTeacherId(id)) {
            throw new TeacherHasCoursesException(id);
        }
        teacherRepository.delete(teacher);
    }
}

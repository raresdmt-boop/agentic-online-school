package ro.mycode.onlineschool.teachers.service;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.mycode.onlineschool.teachers.dto.TeacherResponse;
import ro.mycode.onlineschool.teachers.exceptions.TeacherNotFoundException;
import ro.mycode.onlineschool.teachers.mapper.TeacherMapper;
import ro.mycode.onlineschool.teachers.repository.TeacherRepository;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TeacherQueryServiceImpl implements TeacherQueryService {

    private final TeacherRepository teacherRepository;

    @Override
    public List<TeacherResponse> findAll() {
        return teacherRepository.findAllByOrderByFullNameAscIdAsc().stream()
                .map(TeacherMapper::toResponse)
                .toList();
    }

    @Override
    public TeacherResponse findById(Long id) {
        return teacherRepository.findById(id)
                .map(TeacherMapper::toResponse)
                .orElseThrow(() -> new TeacherNotFoundException(id));
    }
}

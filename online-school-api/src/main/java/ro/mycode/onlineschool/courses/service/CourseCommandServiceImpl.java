package ro.mycode.onlineschool.courses.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.mycode.onlineschool.courses.dto.CourseRequest;
import ro.mycode.onlineschool.courses.dto.CourseResponse;
import ro.mycode.onlineschool.courses.exceptions.CourseAlreadyExistsException;
import ro.mycode.onlineschool.courses.exceptions.CourseNotFoundException;
import ro.mycode.onlineschool.courses.mapper.CourseMapper;
import ro.mycode.onlineschool.courses.model.Course;
import ro.mycode.onlineschool.courses.repository.CourseRepository;

@Service
@RequiredArgsConstructor
@Transactional
public class CourseCommandServiceImpl implements CourseCommandService {

    private final CourseRepository courseRepository;

    @Override
    public CourseResponse create(CourseRequest request) {
        if (courseRepository.existsByTitle(request.title())) {
            throw new CourseAlreadyExistsException(request.title());
        }
        Course saved = courseRepository.save(CourseMapper.toEntity(request));
        return CourseMapper.toResponse(saved);
    }

    @Override
    public CourseResponse update(Long id, CourseRequest request) {
        Course course = courseRepository.findById(id)
                .orElseThrow(() -> new CourseNotFoundException(id));
        if (courseRepository.existsByTitleAndIdNot(request.title(), id)) {
            throw new CourseAlreadyExistsException(request.title());
        }
        CourseMapper.copyToEntity(request, course);
        return CourseMapper.toResponse(courseRepository.save(course));
    }

    @Override
    public void delete(Long id) {
        Course course = courseRepository.findById(id)
                .orElseThrow(() -> new CourseNotFoundException(id));
        courseRepository.delete(course);
    }
}

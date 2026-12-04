package ro.mycode.onlineschool.courses.service;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.mycode.onlineschool.courses.dto.CourseResponse;
import ro.mycode.onlineschool.courses.exceptions.CourseNotFoundException;
import ro.mycode.onlineschool.courses.mapper.CourseMapper;
import ro.mycode.onlineschool.courses.repository.CourseRepository;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CourseQueryServiceImpl implements CourseQueryService {

    private final CourseRepository courseRepository;

    @Override
    public List<CourseResponse> findAll() {
        return courseRepository.findAllByOrderByTitleAscIdAsc().stream()
                .map(CourseMapper::toResponse)
                .toList();
    }

    @Override
    public CourseResponse findById(Long id) {
        return courseRepository.findById(id)
                .map(CourseMapper::toResponse)
                .orElseThrow(() -> new CourseNotFoundException(id));
    }
}

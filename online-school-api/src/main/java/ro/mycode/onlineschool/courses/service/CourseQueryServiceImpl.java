package ro.mycode.onlineschool.courses.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.mycode.onlineschool.courses.dto.CourseResponse;
import ro.mycode.onlineschool.courses.dto.CourseSearchRequest;
import ro.mycode.onlineschool.courses.exceptions.CourseNotFoundException;
import ro.mycode.onlineschool.courses.mapper.CourseMapper;
import ro.mycode.onlineschool.courses.model.Course;
import ro.mycode.onlineschool.courses.repository.CourseRepository;
import ro.mycode.onlineschool.courses.repository.CourseSpecifications;
import ro.mycode.onlineschool.system.PageResponse;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CourseQueryServiceImpl implements CourseQueryService {

    private final CourseRepository courseRepository;

    @Override
    public PageResponse<CourseResponse> search(CourseSearchRequest request) {
        Specification<Course> specification = Specification
                .where(CourseSpecifications.hasTeacher(request.teacherId()))
                .and(CourseSpecifications.titleContains(request.search()));
        Sort sort = Sort.by(Sort.Direction.fromString(request.direction()), request.sort())
                .and(Sort.by(Sort.Direction.ASC, "id"));
        Pageable pageable = PageRequest.of(request.page(), request.size(), sort);
        Page<CourseResponse> page = courseRepository.findAll(specification, pageable)
                .map(CourseMapper::toResponse);
        return PageResponse.from(page);
    }

    @Override
    public CourseResponse findById(Long id) {
        return courseRepository.findById(id)
                .map(CourseMapper::toResponse)
                .orElseThrow(() -> new CourseNotFoundException(id));
    }
}

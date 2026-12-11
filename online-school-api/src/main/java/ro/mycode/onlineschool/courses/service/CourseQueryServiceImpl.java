package ro.mycode.onlineschool.courses.service;

import java.util.List;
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
import ro.mycode.onlineschool.courses.dto.TeachingCourseSearchRequest;
import ro.mycode.onlineschool.courses.exceptions.CourseNotFoundException;
import ro.mycode.onlineschool.courses.mapper.CourseMapper;
import ro.mycode.onlineschool.courses.model.Course;
import ro.mycode.onlineschool.courses.repository.CourseRepository;
import ro.mycode.onlineschool.courses.repository.CourseSpecifications;
import ro.mycode.onlineschool.system.PageResponse;
import ro.mycode.onlineschool.teachers.model.Teacher;
import ro.mycode.onlineschool.teachers.service.TeacherAccountCommandService;
import ro.mycode.onlineschool.users.model.CurrentUser;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CourseQueryServiceImpl implements CourseQueryService {

    private final CourseRepository courseRepository;
    private final TeacherAccountCommandService teacherAccountCommandService;

    @Override
    public PageResponse<CourseResponse> search(CourseSearchRequest request) {
        return page(request.teacherId(), request.search(), request.page(), request.size(), request.sort(),
                request.direction());
    }

    @Override
    public PageResponse<CourseResponse> searchTeaching(CurrentUser user, TeachingCourseSearchRequest request) {
        return teacherAccountCommandService.findOrLinkTeacher(user)
                .map(Teacher::getId)
                .map(teacherId -> page(teacherId, request.search(), request.page(), request.size(),
                        request.sort(), request.direction()))
                .orElseGet(() -> new PageResponse<>(List.of(), request.page(), request.size(), 0, 0));
    }

    @Override
    public CourseResponse findById(Long id) {
        return courseRepository.findById(id)
                .map(CourseMapper::toResponse)
                .orElseThrow(() -> new CourseNotFoundException(id));
    }

    private PageResponse<CourseResponse> page(Long teacherId, String search, int page, int size, String sortField,
            String direction) {
        Specification<Course> specification = Specification
                .where(CourseSpecifications.hasTeacher(teacherId))
                .and(CourseSpecifications.titleContains(search));
        Sort sort = Sort.by(Sort.Direction.fromString(direction), sortField)
                .and(Sort.by(Sort.Direction.ASC, "id"));
        Pageable pageable = PageRequest.of(page, size, sort);
        Page<CourseResponse> result = courseRepository.findAll(specification, pageable)
                .map(CourseMapper::toResponse);
        return PageResponse.from(result);
    }
}

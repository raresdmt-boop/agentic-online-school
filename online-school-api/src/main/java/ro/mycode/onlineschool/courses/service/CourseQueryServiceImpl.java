package ro.mycode.onlineschool.courses.service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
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
import ro.mycode.onlineschool.enrollments.model.EnrollmentStatus;
import ro.mycode.onlineschool.enrollments.repository.ActiveSeatCount;
import ro.mycode.onlineschool.enrollments.repository.EnrollmentRepository;
import ro.mycode.onlineschool.system.PageResponse;
import ro.mycode.onlineschool.teachers.model.Teacher;
import ro.mycode.onlineschool.teachers.service.TeacherAccountCommandService;
import ro.mycode.onlineschool.users.model.CurrentUser;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CourseQueryServiceImpl implements CourseQueryService {

    private final CourseRepository courseRepository;
    private final EnrollmentRepository enrollmentRepository;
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
                .map(course -> CourseMapper.toResponse(course, enrollmentRepository.countByCourseIdAndStatus(
                        course.getId(), EnrollmentStatus.ACTIVE)))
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
        Page<Course> courses = courseRepository.findAll(specification, pageable);
        Map<Long, Long> active = activeByCourse(courses.getContent());
        return PageResponse.from(courses.map(course -> CourseMapper.toResponse(course,
                active.getOrDefault(course.getId(), 0L))));
    }

    private Map<Long, Long> activeByCourse(List<Course> courses) {
        if (courses.isEmpty()) {
            return Map.of();
        }
        return enrollmentRepository.countByCourseIdsAndStatus(
                        courses.stream().map(Course::getId).toList(), EnrollmentStatus.ACTIVE).stream()
                .collect(Collectors.toMap(ActiveSeatCount::getCourseId, ActiveSeatCount::getTotal));
    }
}

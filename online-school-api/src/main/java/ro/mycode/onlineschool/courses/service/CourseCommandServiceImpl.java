package ro.mycode.onlineschool.courses.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.mycode.onlineschool.courses.dto.CourseRequest;
import ro.mycode.onlineschool.courses.dto.CourseResponse;
import ro.mycode.onlineschool.courses.exceptions.CourseAlreadyExistsException;
import ro.mycode.onlineschool.courses.exceptions.CourseNotFoundException;
import ro.mycode.onlineschool.courses.exceptions.CourseNotOwnedException;
import ro.mycode.onlineschool.courses.exceptions.CourseTeacherChangeNotAllowedException;
import ro.mycode.onlineschool.courses.mapper.CourseMapper;
import ro.mycode.onlineschool.courses.model.Course;
import ro.mycode.onlineschool.courses.repository.CourseRepository;
import ro.mycode.onlineschool.enrollments.model.EnrollmentStatus;
import ro.mycode.onlineschool.enrollments.repository.EnrollmentRepository;
import ro.mycode.onlineschool.teachers.exceptions.TeacherNotFoundException;
import ro.mycode.onlineschool.teachers.model.Teacher;
import ro.mycode.onlineschool.teachers.repository.TeacherRepository;
import ro.mycode.onlineschool.teachers.service.TeacherAccountCommandService;
import ro.mycode.onlineschool.users.model.CurrentUser;

@Service
@RequiredArgsConstructor
@Transactional
public class CourseCommandServiceImpl implements CourseCommandService {

    private final CourseRepository courseRepository;
    private final TeacherRepository teacherRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final TeacherAccountCommandService teacherAccountCommandService;

    @Override
    public CourseResponse create(CourseRequest request) {
        if (courseRepository.existsByTitle(request.title())) {
            throw new CourseAlreadyExistsException(request.title());
        }
        Teacher teacher = findTeacher(request.teacherId());
        Course saved = courseRepository.save(CourseMapper.toEntity(request, teacher));
        return CourseMapper.toResponse(saved, 0);
    }

    @Override
    public CourseResponse update(Long id, CourseRequest request) {
        Course course = courseRepository.findById(id)
                .orElseThrow(() -> new CourseNotFoundException(id));
        if (courseRepository.existsByTitleAndIdNot(request.title(), id)) {
            throw new CourseAlreadyExistsException(request.title());
        }
        Teacher teacher = findTeacher(request.teacherId());
        CourseMapper.copyToEntity(request, teacher, course);
        Course saved = courseRepository.save(course);
        return CourseMapper.toResponse(saved, activeEnrollments(saved));
    }

    @Override
    public CourseResponse updateOwn(Long id, CourseRequest request, CurrentUser user) {
        Course course = courseRepository.findById(id)
                .orElseThrow(() -> new CourseNotFoundException(id));
        Teacher own = teacherAccountCommandService.findOrLinkTeacher(user)
                .orElseThrow(CourseNotOwnedException::new);
        if (!own.getId().equals(course.getTeacher().getId())) {
            throw new CourseNotOwnedException();
        }
        if (!own.getId().equals(request.teacherId())) {
            throw new CourseTeacherChangeNotAllowedException();
        }
        return update(id, request);
    }

    @Override
    public void delete(Long id) {
        Course course = courseRepository.findById(id)
                .orElseThrow(() -> new CourseNotFoundException(id));
        courseRepository.delete(course);
    }

    private long activeEnrollments(Course course) {
        return enrollmentRepository.countByCourseIdAndStatus(course.getId(), EnrollmentStatus.ACTIVE);
    }

    private Teacher findTeacher(Long teacherId) {
        return teacherRepository.findById(teacherId)
                .orElseThrow(() -> new TeacherNotFoundException(teacherId));
    }
}

package ro.mycode.onlineschool.courses.mapper;

import ro.mycode.onlineschool.courses.dto.CourseRequest;
import ro.mycode.onlineschool.courses.dto.CourseResponse;
import ro.mycode.onlineschool.courses.model.Course;
import ro.mycode.onlineschool.enrollments.service.SeatRules;
import ro.mycode.onlineschool.teachers.mapper.TeacherMapper;
import ro.mycode.onlineschool.teachers.model.Teacher;

public final class CourseMapper {

    private CourseMapper() {
    }

    public static Course toEntity(CourseRequest request, Teacher teacher) {
        return Course.builder()
                .title(request.title())
                .description(request.description())
                .price(request.price())
                .capacity(request.capacity())
                .teacher(teacher)
                .build();
    }

    public static void copyToEntity(CourseRequest request, Teacher teacher, Course course) {
        course.setTitle(request.title());
        course.setDescription(request.description());
        course.setPrice(request.price());
        course.setCapacity(request.capacity());
        course.setTeacher(teacher);
    }

    public static CourseResponse toResponse(Course course, long activeEnrollments) {
        return new CourseResponse(
                course.getId(),
                course.getTitle(),
                course.getDescription(),
                course.getPrice(),
                course.getCapacity(),
                SeatRules.available(course.getCapacity(), activeEnrollments),
                course.getCreatedAt(),
                TeacherMapper.toResponse(course.getTeacher()));
    }
}

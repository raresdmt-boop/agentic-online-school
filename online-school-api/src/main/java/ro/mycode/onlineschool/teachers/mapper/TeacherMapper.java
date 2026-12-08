package ro.mycode.onlineschool.teachers.mapper;

import ro.mycode.onlineschool.teachers.dto.TeacherRequest;
import ro.mycode.onlineschool.teachers.dto.TeacherResponse;
import ro.mycode.onlineschool.teachers.model.Teacher;

public final class TeacherMapper {

    private TeacherMapper() {
    }

    public static Teacher toEntity(TeacherRequest request) {
        return Teacher.builder()
                .fullName(request.fullName())
                .email(request.email())
                .build();
    }

    public static void copyToEntity(TeacherRequest request, Teacher teacher) {
        teacher.setFullName(request.fullName());
        teacher.setEmail(request.email());
    }

    public static TeacherResponse toResponse(Teacher teacher) {
        return new TeacherResponse(teacher.getId(), teacher.getFullName(), teacher.getEmail());
    }
}

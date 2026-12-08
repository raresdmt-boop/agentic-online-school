package ro.mycode.onlineschool.teachers;

import ro.mycode.onlineschool.teachers.dto.TeacherRequest;
import ro.mycode.onlineschool.teachers.dto.TeacherResponse;
import ro.mycode.onlineschool.teachers.model.Teacher;

public final class TeacherFixtures {

    private TeacherFixtures() {
    }

    public static TeacherRequest anaRequest() {
        return new TeacherRequest("Ana Pop", "ana@school.test");
    }

    public static Teacher ana(Long id) {
        return Teacher.builder().id(id).fullName("Ana Pop").email("ana@school.test").build();
    }

    public static Teacher dan(Long id) {
        return Teacher.builder().id(id).fullName("Dan Ilie").email("dan@school.test").build();
    }

    public static TeacherResponse anaResponse(Long id) {
        return new TeacherResponse(id, "Ana Pop", "ana@school.test");
    }
}

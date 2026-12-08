package ro.mycode.onlineschool.courses;

import java.math.BigDecimal;
import java.time.Instant;
import ro.mycode.onlineschool.courses.dto.CourseRequest;
import ro.mycode.onlineschool.courses.dto.CourseResponse;
import ro.mycode.onlineschool.courses.model.Course;
import ro.mycode.onlineschool.teachers.TeacherFixtures;

public final class CourseFixtures {

    public static final Instant CREATED_AT = Instant.parse("2026-01-15T10:00:00Z");

    private CourseFixtures() {
    }

    public static CourseRequest javaRequest() {
        return new CourseRequest("Java F1", "Intro to Java", new BigDecimal("100.00"), 5, 1L);
    }

    public static Course java(Long id) {
        return Course.builder()
                .id(id)
                .title("Java F1")
                .description("Intro to Java")
                .price(new BigDecimal("100.00"))
                .capacity(5)
                .createdAt(CREATED_AT)
                .teacher(TeacherFixtures.ana(1L))
                .build();
    }

    public static Course spring(Long id) {
        return Course.builder()
                .id(id)
                .title("Spring Boot")
                .description("REST APIs")
                .price(new BigDecimal("150.00"))
                .capacity(10)
                .createdAt(CREATED_AT)
                .teacher(TeacherFixtures.dan(2L))
                .build();
    }

    public static CourseResponse javaResponse(Long id) {
        return new CourseResponse(id, "Java F1", "Intro to Java", new BigDecimal("100.00"), 5, 5, CREATED_AT,
                TeacherFixtures.anaResponse(1L));
    }
}

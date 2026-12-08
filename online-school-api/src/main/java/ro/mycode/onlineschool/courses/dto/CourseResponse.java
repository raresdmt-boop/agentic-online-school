package ro.mycode.onlineschool.courses.dto;

import java.math.BigDecimal;
import java.time.Instant;
import ro.mycode.onlineschool.teachers.dto.TeacherResponse;

public record CourseResponse(
        Long id,
        String title,
        String description,
        BigDecimal price,
        Integer capacity,
        Integer availableSeats,
        Instant createdAt,
        TeacherResponse teacher) {
}

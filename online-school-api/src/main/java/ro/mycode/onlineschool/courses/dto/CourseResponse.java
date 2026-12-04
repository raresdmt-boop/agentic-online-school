package ro.mycode.onlineschool.courses.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record CourseResponse(
        Long id,
        String title,
        String description,
        BigDecimal price,
        Integer capacity,
        Integer availableSeats,
        Instant createdAt) {
}

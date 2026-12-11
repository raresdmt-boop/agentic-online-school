package ro.mycode.onlineschool.courses.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;

/** Same parameters as the public list, without {@code teacherId}: the teacher comes from the token. */
public record TeachingCourseSearchRequest(
        String search,
        @Min(0) Integer page,
        @Min(1) @Max(50) Integer size,
        @Pattern(regexp = "title|price|createdAt", message = "must be one of: title, price, createdAt") String sort,
        @Pattern(regexp = "asc|desc", message = "must be one of: asc, desc") String direction) {

    public TeachingCourseSearchRequest {
        page = page == null ? 0 : page;
        size = size == null ? 12 : size;
        sort = sort == null ? "title" : sort;
        direction = direction == null ? "asc" : direction;
    }
}

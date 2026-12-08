package ro.mycode.onlineschool.courses.repository;

import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;
import ro.mycode.onlineschool.courses.model.Course;

public final class CourseSpecifications {

    private static final char ESCAPE = '\\';

    private CourseSpecifications() {
    }

    public static Specification<Course> hasTeacher(Long teacherId) {
        return (root, query, builder) -> teacherId == null
                ? null
                : builder.equal(root.get("teacher").get("id"), teacherId);
    }

    public static Specification<Course> titleContains(String search) {
        return (root, query, builder) -> search == null || search.isBlank()
                ? null
                : builder.like(builder.lower(root.get("title")), containsPattern(search), ESCAPE);
    }

    private static String containsPattern(String search) {
        String literal = search.trim().toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + literal + "%";
    }
}

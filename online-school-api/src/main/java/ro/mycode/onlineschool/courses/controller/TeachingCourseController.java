package ro.mycode.onlineschool.courses.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ro.mycode.onlineschool.courses.dto.CourseResponse;
import ro.mycode.onlineschool.courses.dto.TeachingCourseSearchRequest;
import ro.mycode.onlineschool.courses.service.CourseQueryService;
import ro.mycode.onlineschool.system.PageResponse;
import ro.mycode.onlineschool.users.model.CurrentUser;

@RestController
@RequestMapping("/api/teaching/courses")
@RequiredArgsConstructor
public class TeachingCourseController {

    private final CourseQueryService courseQueryService;

    @GetMapping
    @PreAuthorize("hasAuthority('COURSE_WRITE_OWN')")
    public PageResponse<CourseResponse> searchMine(@Valid TeachingCourseSearchRequest request,
            JwtAuthenticationToken authentication) {
        return courseQueryService.searchTeaching(CurrentUser.from(authentication.getToken()), request);
    }
}

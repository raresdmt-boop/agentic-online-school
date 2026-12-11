package ro.mycode.onlineschool.enrollments.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ro.mycode.onlineschool.enrollments.dto.EnrollmentResponse;
import ro.mycode.onlineschool.enrollments.dto.TeachingEnrollmentSearchRequest;
import ro.mycode.onlineschool.enrollments.service.EnrollmentCommandService;
import ro.mycode.onlineschool.enrollments.service.EnrollmentQueryService;
import ro.mycode.onlineschool.system.PageResponse;
import ro.mycode.onlineschool.users.model.CurrentUser;

@RestController
@RequestMapping("/api/teaching/enrollments")
@RequiredArgsConstructor
public class TeachingEnrollmentController {

    private final EnrollmentCommandService enrollmentCommandService;
    private final EnrollmentQueryService enrollmentQueryService;

    @GetMapping
    @PreAuthorize("hasAuthority('ENROLLMENT_READ_TEACHING')")
    public PageResponse<EnrollmentResponse> search(@Valid TeachingEnrollmentSearchRequest request,
            JwtAuthenticationToken authentication) {
        return enrollmentQueryService.searchTeaching(CurrentUser.from(authentication.getToken()), request);
    }

    @PatchMapping("/{id}/complete")
    @PreAuthorize("hasAuthority('ENROLLMENT_COMPLETE_TEACHING')")
    public EnrollmentResponse complete(@PathVariable Long id, JwtAuthenticationToken authentication) {
        return enrollmentCommandService.complete(CurrentUser.from(authentication.getToken()), id);
    }
}

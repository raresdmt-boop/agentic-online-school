package ro.mycode.onlineschool.enrollments.controller;

import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ro.mycode.onlineschool.enrollments.dto.EnrollmentRequest;
import ro.mycode.onlineschool.enrollments.dto.EnrollmentResponse;
import ro.mycode.onlineschool.enrollments.service.EnrollmentCommandService;
import ro.mycode.onlineschool.enrollments.service.EnrollmentQueryService;
import ro.mycode.onlineschool.users.model.CurrentUser;

@RestController
@RequestMapping("/api/enrollments")
@RequiredArgsConstructor
public class EnrollmentController {

    private final EnrollmentCommandService enrollmentCommandService;
    private final EnrollmentQueryService enrollmentQueryService;

    @PostMapping
    @PreAuthorize("hasAuthority('ENROLLMENT_CREATE')")
    public ResponseEntity<EnrollmentResponse> enroll(@Valid @RequestBody EnrollmentRequest request,
            JwtAuthenticationToken authentication) {
        EnrollmentResponse created = enrollmentCommandService.enroll(
                CurrentUser.from(authentication.getToken()), request.courseId());
        return ResponseEntity.created(URI.create("/api/enrollments/" + created.id())).body(created);
    }

    @GetMapping
    @PreAuthorize("hasAuthority('ENROLLMENT_READ_OWN')")
    public List<EnrollmentResponse> findMine(JwtAuthenticationToken authentication) {
        return enrollmentQueryService.findMine(CurrentUser.from(authentication.getToken()));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('ENROLLMENT_READ_OWN')")
    public EnrollmentResponse findMineById(@PathVariable Long id, JwtAuthenticationToken authentication) {
        return enrollmentQueryService.findMineById(CurrentUser.from(authentication.getToken()), id);
    }

    @PatchMapping("/{id}/cancel")
    @PreAuthorize("hasAuthority('ENROLLMENT_CREATE')")
    public EnrollmentResponse cancel(@PathVariable Long id, JwtAuthenticationToken authentication) {
        return enrollmentCommandService.cancel(CurrentUser.from(authentication.getToken()), id);
    }
}

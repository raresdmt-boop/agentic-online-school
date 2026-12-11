package ro.mycode.onlineschool.enrollments.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ro.mycode.onlineschool.enrollments.dto.AdminEnrollmentSearchRequest;
import ro.mycode.onlineschool.enrollments.dto.EnrollmentResponse;
import ro.mycode.onlineschool.enrollments.service.EnrollmentQueryService;
import ro.mycode.onlineschool.system.PageResponse;

@RestController
@RequestMapping("/api/admin/enrollments")
@RequiredArgsConstructor
public class AdminEnrollmentController {

    private final EnrollmentQueryService enrollmentQueryService;

    @GetMapping
    @PreAuthorize("hasAuthority('ENROLLMENT_READ_ALL')")
    public PageResponse<EnrollmentResponse> search(@Valid AdminEnrollmentSearchRequest request) {
        return enrollmentQueryService.searchAll(request);
    }
}

package org.example.studentservice.interfaces;

import java.time.Instant;
import java.util.UUID;

import org.example.studentservice.dto.ClassDetailResponseDto;
import org.example.studentservice.dto.ClassSummaryResponseDto;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.live_class_backend.commons.pagination.PageResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import reactor.core.publisher.Mono;

/**
 * Browse classes and the class detail page. Public: works signed out. With a student token each class also
 * says whether the student holds a seat or is on the waitlist ("me").
 */
@Tag(name = "Classes (public)")
@RestController
@RequestMapping("/api/students")
public interface ClassCatalogService {

    @Operation(summary = "Upcoming published classes, soonest first. Filters are optional; sort by startsAt or priceMinor")
    @GetMapping("/classes")
    Mono<PageResponse<ClassSummaryResponseDto>> browseClasses(
            @RequestParam(required = false) String subject,
            @RequestParam(required = false) String grade,
            @RequestParam(required = false) String language,
            @RequestParam(required = false) UUID teacherId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            Pageable pageable);

    @Operation(summary = "Class detail page (also cancelled or past classes, so enrolled students can open them)")
    @GetMapping("/classes/{classId}")
    Mono<ClassDetailResponseDto> getClassById(@PathVariable UUID classId);
}

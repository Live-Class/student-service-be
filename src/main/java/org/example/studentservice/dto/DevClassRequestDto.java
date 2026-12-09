package org.example.studentservice.dto;

import java.time.Instant;
import java.util.UUID;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** POST /api/students/dev/classes: what teacher-service will publish on class.events. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DevClassRequestDto {

    /** Leave out to create a class; give it to replace one. */
    private UUID id;

    private UUID teacherId;

    @Size(max = 120)
    private String teacherName;

    @NotBlank
    @Size(max = 150)
    private String title;

    @Size(max = 500)
    private String description;

    @NotBlank
    @Size(max = 60)
    private String subject;

    @Size(max = 30)
    private String grade;

    @Pattern(regexp = "[a-z]{2}")
    private String language;

    @NotNull
    private Instant startsAt;

    @NotNull
    @Min(15)
    @Max(240)
    private Integer durationMinutes;

    @NotNull
    @Min(1)
    @Max(60)
    private Integer maxSeats;

    @NotNull
    @Min(0)
    private Long priceMinor;

    @Pattern(regexp = "[A-Z]{3}")
    private String currency;

    @Min(0)
    @Max(72)
    private Integer refundCutoffHours;

    private Boolean clipsAllowed;
}

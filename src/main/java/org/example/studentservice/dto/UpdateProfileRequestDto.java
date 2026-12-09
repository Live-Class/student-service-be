package org.example.studentservice.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** PATCH /api/students/me. Fields left out (null) keep their current value. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateProfileRequestDto {

    @Size(max = 120)
    private String displayName;

    @Size(max = 30)
    private String grade;

    @Pattern(regexp = "[A-Za-z]{2}", message = "must be a 2-letter country code")
    private String country;

    @Pattern(regexp = "en|es|fr", message = "must be en, es or fr")
    private String language;

    /** IANA name such as Asia/Kolkata. */
    @Size(max = 60)
    private String timeZone;

    @Pattern(regexp = "[A-Za-z]{3}", message = "must be a 3-letter currency code")
    private String currency;

    private Boolean showNameInChat;
}

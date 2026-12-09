package org.example.studentservice.dto;

import java.util.UUID;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** The teacher of a class. rating and reviewCount are only filled on the class detail page. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TeacherDto {

    private UUID id;

    private String name;

    private Double rating;

    private Long reviewCount;
}

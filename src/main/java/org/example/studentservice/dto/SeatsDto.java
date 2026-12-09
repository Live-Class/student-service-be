package org.example.studentservice.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Seats of a class. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SeatsDto {

    private int max;

    private int taken;

    private int left;
}

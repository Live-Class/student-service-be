package org.example.studentservice.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Amount in minor units: 25000 with INR is 250.00 rupees. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PriceDto {

    private long amountMinor;

    private String currency;
}

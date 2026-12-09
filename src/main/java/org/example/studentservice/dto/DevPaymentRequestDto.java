package org.example.studentservice.dto;

import jakarta.validation.constraints.NotNull;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** POST /api/students/dev/enrolments/{id}/payment: what payment-service will publish on payment.events. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DevPaymentRequestDto {

    @NotNull
    private Boolean succeeded;
}

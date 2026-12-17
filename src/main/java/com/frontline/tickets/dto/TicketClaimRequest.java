
package com.frontline.tickets.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record TicketClaimRequest(
        @NotNull Long ticketTypeId,
        @NotBlank String buyerId,
        @Min(1) @Max(10) int quantity) {
}

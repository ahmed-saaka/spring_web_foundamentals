package com.frontline.tickets.dto;

import com.frontline.tickets.domain.TicketClaimRules;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record TicketClaimRequest(
        @NotNull
        Long ticketTypeId,

        @Size(max = 100)
        @NotBlank
        String buyerId,

        @Min(1)
        @Max(TicketClaimRules.MAX_CLAIM_QUANTITY)
        int quantity
) {

}

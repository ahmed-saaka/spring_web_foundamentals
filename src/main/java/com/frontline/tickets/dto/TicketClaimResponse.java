package com.frontline.tickets.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record TicketClaimResponse(Long claimId, Long eventId, Long ticketTypeId, String buyerId, int quantity, BigDecimal unitPrice, BigDecimal totalPrice, LocalDateTime createdAt) {
}
    


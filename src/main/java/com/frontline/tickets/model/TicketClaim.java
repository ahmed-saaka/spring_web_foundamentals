
package com.frontline.tickets.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class TicketClaim {

    private final Long id;
    private final Long eventId;
    private final Long ticketTypeId;
    private final String buyerId;
    private final int quantity;
    private final BigDecimal unitPrice;
    private final BigDecimal totalPrice;
    private final LocalDateTime createdAt;
    private final String eventName;
    private final String ticketTypeName;

    public TicketClaim(
            Long id,
            Long eventId,
            Long ticketTypeId,
            String buyerId,
            int quantity,
            BigDecimal unitPrice,
            BigDecimal totalPrice,
            LocalDateTime createdAt,
            String eventName,
            String ticketTypeName) {

        this.id = id;
        this.eventId = eventId;
        this.ticketTypeId = ticketTypeId;
        this.buyerId = buyerId;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        this.totalPrice = totalPrice;
        this.createdAt = createdAt;
        this.eventName = eventName;
        this.ticketTypeName = ticketTypeName;
    }

    public Long getId() {
        return id;
    }

    public Long getEventId() {
        return eventId;
    }

    public Long getTicketTypeId() {
        return ticketTypeId;
    }

    public String getBuyerId() {
        return buyerId;
    }

    public int getQuantity() {
        return quantity;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public BigDecimal getTotalPrice() {
        return totalPrice;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public String getEventName() {
        return eventName;
    }

    public String getTicketTypeName() {
        return ticketTypeName;
    }
}

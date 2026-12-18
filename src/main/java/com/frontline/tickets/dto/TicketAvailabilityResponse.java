package com.frontline.tickets.dto;

public record TicketAvailabilityResponse(Long ticketTypeId, String name, int capacity, int claimedCount, int availableCount, int maxPerRequest) {

} 

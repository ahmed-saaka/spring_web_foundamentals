package com.frontline.tickets.service;

import java.math.BigDecimal;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.frontline.tickets.dto.TicketClaimRequest;
import com.frontline.tickets.dto.TicketClaimResponse;
import com.frontline.tickets.exception.ConflictException;
import com.frontline.tickets.exception.NotFoundException;
import com.frontline.tickets.model.Event;
import com.frontline.tickets.model.TicketClaim;
import com.frontline.tickets.model.TicketType;
import com.frontline.tickets.repository.EventRepository;
import com.frontline.tickets.repository.TicketClaimRepository;
import com.frontline.tickets.repository.TicketTypeRepository;

@Service
public class TicketClaimService {

    private final TicketClaimRepository ticketClaimRepository;
    private final TicketTypeRepository ticketTypeRepository;
    private final EventRepository eventRepository;

    public TicketClaimService(
            TicketClaimRepository ticketClaimRepository,
            TicketTypeRepository ticketTypeRepository,
            EventRepository eventRepository) {

        this.ticketClaimRepository = ticketClaimRepository;
        this.ticketTypeRepository = ticketTypeRepository;
        this.eventRepository = eventRepository;
    }

    @Transactional
    public TicketClaimResponse claim(
            Long eventId,
            TicketClaimRequest ticketClaimRequest,
            String idempotencyKey) {

        // Serialise requests that share an idempotency key. The advisory lock is
        // released when this transaction commits or rolls back.
        ticketClaimRepository.lockIdempotencyKey(idempotencyKey);

        // Check whether this idempotency key has been used before.
        Optional<TicketClaim> existingClaim = ticketClaimRepository.findByKey(idempotencyKey);

        if (existingClaim.isPresent()) {
            TicketClaim existing = existingClaim.get();

            // The same key cannot be used for a different request.
            if (!existing.getEventId().equals(eventId)
                    || !existing.getTicketTypeId().equals(ticketClaimRequest.ticketTypeId())
                    || !existing.getBuyerId().equals(ticketClaimRequest.buyerId())
                    || existing.getQuantity() != ticketClaimRequest.quantity()) {

                throw new ConflictException(
                        "Idempotency key already used for a different request");
            }

            // Same key and same request: return the original claim.
            return toResponse(existing);
        }

        // Find the event.
        Optional<Event> existingEvent = eventRepository.findById(eventId);

        if (existingEvent.isEmpty()) {
            throw new NotFoundException("Event " + eventId + " not found");
        }

        Event event = existingEvent.get();

        // Find the ticket type.
        Optional<TicketType> existingTicketType = ticketTypeRepository.findById(ticketClaimRequest.ticketTypeId());

        if (existingTicketType.isEmpty()) {
            throw new NotFoundException("Ticket type not found");
        }

        TicketType ticketType = existingTicketType.get();

        // Make sure the ticket type belongs to this event.
        if (!ticketType.getEventId().equals(eventId)) {
            throw new NotFoundException("Ticket type not available for this event");
        }

        BigDecimal totalPrice = ticketType.getPrice()
                .multiply(BigDecimal.valueOf(ticketClaimRequest.quantity()));

        // Reserve tickets only if enough capacity remains.
        if (!ticketClaimRepository.reserveTickets(
                ticketType.getId(), ticketClaimRequest.quantity())) {

            throw new ConflictException("Not enough tickets available");
        }

        TicketClaim claim = new TicketClaim(
                null,
                eventId,
                ticketType.getId(),
                ticketClaimRequest.buyerId(),
                ticketClaimRequest.quantity(),
                ticketType.getPrice(),
                totalPrice,
                null,
                event.getName(),
                ticketType.getName());

        TicketClaim savedClaim = ticketClaimRepository.save(claim, idempotencyKey);

        return toResponse(savedClaim);
    }

    public TicketClaimResponse findByIdAndEventId(Long claimId, Long eventId) {
        TicketClaim ticketClaim = ticketClaimRepository
                .findByIdAndEventId(claimId, eventId)
                .orElseThrow(() -> new NotFoundException(
                        "Ticket claim not found"));

        return toResponse(ticketClaim);
    }

    private TicketClaimResponse toResponse(TicketClaim ticketClaim) {
        return new TicketClaimResponse(
                ticketClaim.getId(),
                ticketClaim.getEventId(),
                ticketClaim.getTicketTypeId(),
                ticketClaim.getBuyerId(),
                ticketClaim.getQuantity(),
                ticketClaim.getUnitPrice(),
                ticketClaim.getTotalPrice(),
                ticketClaim.getCreatedAt());
    }
}

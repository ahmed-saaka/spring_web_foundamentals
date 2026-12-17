package com.frontline.tickets.service;

import java.math.BigDecimal;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.frontline.tickets.repository.TicketClaimRepository;
import com.frontline.tickets.repository.TicketTypeRepository;

import com.frontline.tickets.dto.TicketClaimRequest;
import com.frontline.tickets.model.Event;
import com.frontline.tickets.exception.ConflictException;
import com.frontline.tickets.exception.NotFoundException;
import com.frontline.tickets.model.TicketClaim;
import com.frontline.tickets.model.TicketType;
import com.frontline.tickets.repository.EventRepository;
import com.frontline.tickets.dto.TicketClaimResponse;


@Service
public class TicketClaimService {
    private final TicketClaimRepository ticketClaimRepository;
    private final TicketTypeRepository ticketTypeRepository;
    private final EventRepository eventRepository;


    public TicketClaimService( TicketClaimRepository ticketClaimRepository, TicketTypeRepository ticketTypeRepository, EventRepository eventRepository){
        this.ticketClaimRepository = ticketClaimRepository;
        this.ticketTypeRepository = ticketTypeRepository;
        this.eventRepository = eventRepository;
    }
    @Transactional

    public TicketClaimResponse claim(Long eventId, TicketClaimRequest ticketClaimRequest, String idempotencyKey){
        Optional<TicketClaim> existingClaim = ticketClaimRepository.findByKey(idempotencyKey);
        if(existingClaim.isPresent()){
            return toResponse(existingClaim.get());
        }
        Optional  <Event> existingEvent = eventRepository.findById(eventId);
        if (existingEvent.isEmpty()){
            throw new NotFoundException("Event " + eventId + " Not found");
      
        }
        Event event =   existingEvent.get();

              
       

        Optional <TicketType> existingTicketType = ticketTypeRepository.findById(ticketClaimRequest.ticketTypeId());
        if (existingTicketType.isEmpty()){
          
           throw new NotFoundException("Ticket type not found");
          
        }
          TicketType ticketType=  existingTicketType.get();
        

          if (!ticketType.getEventId().equals(eventId)){
            throw new NotFoundException("Ticket type not available for this event");
            
          }
          BigDecimal totalPrice = ticketType.getPrice().multiply(BigDecimal.valueOf(ticketClaimRequest.quantity()));


          if (!ticketClaimRepository.reserveTickets(ticketType.getId(), ticketClaimRequest.quantity())){
            throw new ConflictException("not enough ticket");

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
    ticketType.getName()
);
TicketClaim savedClaim = ticketClaimRepository.save(claim, idempotencyKey);
return toResponse (savedClaim);
        }
    
    

    private TicketClaimResponse toResponse(TicketClaim ticketClaim){
          return new TicketClaimResponse(
         ticketClaim.getId(),
        ticketClaim.getEventId(),
        ticketClaim.getTicketTypeId(),
        ticketClaim.getBuyerId(),
        ticketClaim.getQuantity(),
        ticketClaim.getUnitPrice(),
        ticketClaim.getTotalPrice(),
        ticketClaim.getCreatedAt()
    );   
    }
    
    
}

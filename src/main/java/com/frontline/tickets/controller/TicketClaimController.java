package com.frontline.tickets.controller;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.frontline.tickets.dto.TicketClaimRequest;
import com.frontline.tickets.dto.TicketTypeResponse;
import com.frontline.tickets.service.TicketClaimService;
import org.springframework.web.bind.annotation.RequestBody;
import jakarta.validation.Valid;
 import com.frontline.tickets.dto.TicketClaimResponse;
    
   


@RestController
@RequestMapping("/api/events/{eventId}/claims")
public class TicketClaimController {
    private final TicketClaimService ticketClaimService;
   
    public TicketClaimController(TicketClaimService ticketClaimService){
        this.ticketClaimService=ticketClaimService;


    }

     @PostMapping
     public TicketClaimResponse createClaim(@PathVariable Long eventId, @Valid @RequestBody TicketClaimRequest ticketClaimRequest, @RequestHeader("Idempotency-Key") String idempotencyKey){
        return ticketClaimService.claim(eventId, ticketClaimRequest, idempotencyKey);

     }


  


}

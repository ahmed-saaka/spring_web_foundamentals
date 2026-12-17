package com.frontline.tickets.controller;
import java.net.URI;
import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.frontline.tickets.dto.TicketClaimRequest;
import com.frontline.tickets.service.TicketClaimService;
import org.springframework.web.bind.annotation.RequestBody;
import com.frontline.tickets.dto.TicketClaimResponse;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
    
   


@RestController
@RequestMapping("/api/events/{eventId}/claims")
public class TicketClaimController {
    private final TicketClaimService ticketClaimService;
   
    public TicketClaimController(TicketClaimService ticketClaimService){
        this.ticketClaimService=ticketClaimService;
    }

    @PostMapping
    public ResponseEntity<TicketClaimResponse> createClaim(
            @PathVariable Long eventId,
            @Valid @RequestBody TicketClaimRequest ticketClaimRequest,
            @RequestHeader("Idempotency-Key") String idempotencyKey) {

        TicketClaimResponse response =
                ticketClaimService.claim(eventId, ticketClaimRequest, idempotencyKey);

        URI location = ServletUriComponentsBuilder
                .fromCurrentRequest()
                .path("/{claimId}")
                .buildAndExpand(response.claimId())
                .toUri();

        return ResponseEntity.created(location).body(response);
    }

}

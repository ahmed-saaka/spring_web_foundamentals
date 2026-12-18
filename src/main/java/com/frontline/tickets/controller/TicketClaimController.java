
package com.frontline.tickets.controller;

import java.net.URI;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import com.frontline.tickets.dto.TicketClaimRequest;
import com.frontline.tickets.dto.TicketClaimResponse;
import com.frontline.tickets.service.TicketClaimService;
import com.frontline.tickets.web.GlobalExceptionHandler;

import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Content;

@Validated
@RestController
@RequestMapping("/api/events/{eventId}/claims")
public class TicketClaimController {

    private final TicketClaimService ticketClaimService;

    public TicketClaimController(TicketClaimService ticketClaimService) {
        this.ticketClaimService = ticketClaimService;
    }

    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Ticket claim created successfully", headers = @Header(name = "Location", description = "URI of the newly created claim", schema = @Schema(type = "string")), content = @Content(mediaType = "application/json", schema = @Schema(implementation = TicketClaimResponse.class))),
            @ApiResponse(responseCode = "400", description = "Invalid request data or missing required header", content = @Content(mediaType = "application/json", schema = @Schema(implementation = GlobalExceptionHandler.ApiError.class))),
            @ApiResponse(responseCode = "404", description = "Event or ticket type not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = GlobalExceptionHandler.ApiError.class))),
            @ApiResponse(responseCode = "409", description = "Insufficient ticket availability or claim conflict", content = @Content(mediaType = "application/json", schema = @Schema(implementation = GlobalExceptionHandler.ApiError.class)))
    })
    @PostMapping
    public ResponseEntity<TicketClaimResponse> createClaim(
            @PathVariable Long eventId,
            @Valid @RequestBody TicketClaimRequest ticketClaimRequest,
            @RequestHeader("Idempotency-Key")@Size(max =255) String idempotencyKey) {

        TicketClaimResponse response = ticketClaimService.claim(eventId, ticketClaimRequest, idempotencyKey);

        URI location = ServletUriComponentsBuilder
                .fromCurrentRequest()
                .path("/{claimId}")
                .buildAndExpand(response.claimId())
                .toUri();

        return ResponseEntity.created(location).body(response);
    }

    @GetMapping("/{claimId}")
    public ResponseEntity<TicketClaimResponse> getClaim(
            @PathVariable Long eventId,
            @PathVariable Long claimId) {

        TicketClaimResponse response = ticketClaimService.findByIdAndEventId(claimId, eventId);

        return ResponseEntity.ok(response);
    }
}

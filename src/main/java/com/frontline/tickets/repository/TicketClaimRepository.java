package com.frontline.tickets.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import com.frontline.tickets.model.TicketClaim;

@Repository
public class TicketClaimRepository {

    private static final String CLAIM_COLUMNS =
            "id, event_id, ticket_type_id, buyer_id, quantity, unit_price, total_price, created_at, "
            + "event_name, ticket_type_name";

    private final JdbcTemplate jdbcTemplate;

    public TicketClaimRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Optional<TicketClaim> findByKey(String idempotencyKey) {
        List<TicketClaim> ticketClaims = jdbcTemplate.query(
                "SELECT " + CLAIM_COLUMNS + " FROM ticket_claims WHERE idempotency_key = ? LIMIT 1",
                (rs, rowNum) -> new TicketClaim(
                        rs.getLong("id"),
                        rs.getLong("event_id"),
                        rs.getLong("ticket_type_id"),
                        rs.getString("buyer_id"),
                        rs.getInt("quantity"),
                        rs.getBigDecimal("unit_price"),
                        rs.getBigDecimal("total_price"),
                        rs.getTimestamp("created_at").toLocalDateTime(),
                        rs.getString("event_name"),
                        rs.getString("ticket_type_name")),
                idempotencyKey);

        return ticketClaims.stream().findFirst();
    }

    public Optional<TicketClaim> findByIdAndEventId(Long claimId, Long eventId) {
        List<TicketClaim> ticketClaims = jdbcTemplate.query(
                "SELECT " + CLAIM_COLUMNS + " FROM ticket_claims WHERE id = ? AND event_id = ?",
                (rs, rowNum) -> new TicketClaim(
                        rs.getLong("id"),
                        rs.getLong("event_id"),
                        rs.getLong("ticket_type_id"),
                        rs.getString("buyer_id"),
                        rs.getInt("quantity"),
                        rs.getBigDecimal("unit_price"),
                        rs.getBigDecimal("total_price"),
                        rs.getTimestamp("created_at").toLocalDateTime(),
                        rs.getString("event_name"),
                        rs.getString("ticket_type_name")),
                claimId,
                eventId);

        return ticketClaims.stream().findFirst();
    }

    public boolean reserveTickets(Long ticketTypeId, int quantity) {
        int updatedRows = jdbcTemplate.update(
                "UPDATE ticket_types SET claimed_count = claimed_count + ? WHERE id = ? AND claimed_count + ? <= capacity",
                quantity,
                ticketTypeId,
                quantity);

        return updatedRows > 0;
    }

    public TicketClaim save(TicketClaim t, String idempotencyKey) {
        int inserted = jdbcTemplate.update(
                "INSERT INTO ticket_claims(event_id,ticket_type_id,buyer_id,quantity,unit_price,total_price,event_name,ticket_type_name,idempotency_key) VALUES(?,?,?,?,?,?,?,?,?)",
                t.getEventId(),
                t.getTicketTypeId(),
                t.getBuyerId(),
                t.getQuantity(),
                t.getUnitPrice(),
                t.getTotalPrice(),
                t.getEventName(),
                t.getTicketTypeName(),
                idempotencyKey);

        if (inserted != 1) {
            throw new IllegalStateException("Claim insert did not create exactly one row");
        }

        return findByKey(idempotencyKey)
                .orElseThrow(() -> new IllegalStateException(
                        "Saved claim could not be found"));
    }

    public void lockIdempotencyKey(String idempotencyKey) {
        jdbcTemplate.execute(
                (java.sql.Connection connection) -> {
                    try (var statement = connection.prepareStatement(
                            "SELECT pg_advisory_xact_lock(hashtextextended(?, 0))")) {
                        statement.setString(1, idempotencyKey);
                        statement.execute();
                    }
                    return null;
                });
    }
}

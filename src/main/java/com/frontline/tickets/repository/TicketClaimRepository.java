package com.frontline.tickets.repository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import java.util.Optional;
import com.frontline.tickets.model.TicketClaim;
import com.frontline.tickets.model.TicketType;

import java.util.List;

@Repository
public class TicketClaimRepository {
    private  final JdbcTemplate jdbcTemplate;


    public TicketClaimRepository(JdbcTemplate jdbcTemplate){
        this.jdbcTemplate=jdbcTemplate;
    }

    public Optional<TicketClaim> findByKey(String idempotencyKey){
            List<TicketClaim> ticketClaims = jdbcTemplate.query(
                    "SELECT * FROM ticket_claims WHERE idempotency_key = ?",
                    (rs, numRow) -> new TicketClaim(
                            rs.getLong("id"),
                            rs.getLong("event_id"),
                            rs.getLong("ticket_type_id"),
                            rs.getString("buyer_id"),
                            rs.getInt("quantity"),
                            rs.getBigDecimal("unit_price"),
                            rs.getBigDecimal("total_price"),
                            rs.getTimestamp("created_at").toLocalDateTime(),
                            rs.getString("event_name"),
                            rs.getString("ticket_type_name")
                    ),
                    idempotencyKey
            );
            return ticketClaims.stream().findFirst();
    }


    public boolean reserveTickets(Long ticketTypeId, int quantity){
        int reservedTicket = jdbcTemplate.update("UPDATE ticket_types  SET claimed_count = claimed_count + ? WHERE id = ? AND claimed_count + ? <= capacity;",
                        quantity,
                        ticketTypeId,
                        quantity
                    );
                    return reservedTicket>0;
    }

    public TicketClaim save(TicketClaim t, String idempotencyKey){
        if (t.getId() != null) {
            return t;
        }

        jdbcTemplate.update("INSERT INTO ticket_claims(event_id,ticket_type_id,buyer_id,quantity,unit_price,total_price,event_name,ticket_type_name,idempotency_key) VALUES(?,?,?,?,?,?,?,?,?)",
            t.getEventId(),
            t.getTicketTypeId(),
            t.getBuyerId(),
            t.getQuantity(),
            t.getUnitPrice(),
            t.getTotalPrice(),
            t.getEventName(),
            t.getTicketTypeName(),
            idempotencyKey
        );
        return findByKey(idempotencyKey)
        .orElseThrow(()-> new RuntimeException("saved claimed could not be found"));
    
    
}
}

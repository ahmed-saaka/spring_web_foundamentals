package com.frontline.tickets.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import com.frontline.tickets.model.TicketType;

@Repository
public class TicketTypeRepository {

    private final JdbcTemplate jdbcTemplate;

    public TicketTypeRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<TicketType> findAll() {
        return jdbcTemplate.query("SELECT * FROM ticket_types ORDER BY id", (rs, rowNum) -> new TicketType(
                rs.getLong("id"),
                rs.getLong("event_id"),
                rs.getString("name"),
                rs.getBigDecimal("price"),
                rs.getInt("capacity"),
                rs.getInt("claimed_count")));

    }

    public List<TicketType> findByEventId(Long eventId) {
        return jdbcTemplate.query("SELECT * FROM ticket_types WHERE event_id = ?",
                (rs, numRow) -> new TicketType(
                        rs.getLong("id"),
                        rs.getLong("event_id"),
                        rs.getString("name"),
                        rs.getBigDecimal("price"),
                        rs.getInt("capacity"),
                        rs.getInt("claimed_count")

                ),
                eventId);

    }

    public Optional<TicketType> findById(Long id) {

        List<TicketType> ticketTypes = jdbcTemplate.query("SELECt * FROM ticket_types WHERE id = ?",
                (rs, rowNum) -> new TicketType(
                        rs.getLong("id"),
                        rs.getLong("event_id"),
                        rs.getString("name"),
                        rs.getBigDecimal("price"),
                        rs.getInt("capacity"),
                        rs.getInt("claimed_count")),
                id

        );
        return ticketTypes.stream().findFirst();

    }

    public TicketType save(TicketType t) {
        if (t.getId() == null) {
            Long id = jdbcTemplate.queryForObject(
                    "INSERT INTO ticket_types (event_id, name, price, capacity, claimed_count) VALUES (?, ?, ?, ?, ?) RETURNING id",
                    Long.class,
                    t.getEventId(),
                    t.getName(),
                    t.getPrice(),
                    t.getCapacity(),
                    t.getClaimedCount());

            return new TicketType(
                    id,
                    t.getEventId(),
                    t.getName(),
                    t.getPrice(),
                    t.getCapacity(),
                    t.getClaimedCount());
        }

        jdbcTemplate.update(
                "UPDATE ticket_types SET event_id = ?, name = ?, price = ?, capacity = ? WHERE id = ?",
                t.getEventId(),
                t.getName(),
                t.getPrice(),
                t.getCapacity(),
                t.getId());

        return t;
    }

    public void deleteById(Long id) {
        jdbcTemplate.update("DELETE FROM ticket_types WHERE id = ?", id);
    }
}

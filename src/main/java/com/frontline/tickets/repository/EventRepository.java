package com.frontline.tickets.repository;

import com.frontline.tickets.model.Event;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class EventRepository {

    private final JdbcTemplate jdbcTemplate;

    public EventRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    //     save(new Event(null, "Highlife Night", "Accra Arena", LocalDateTime.of(2026, 12, 19, 20, 0)));
    //     save(new Event(null, "Tech in Kumasi", "Kumasi City Hall", LocalDateTime.of(2027, 1, 23, 9, 0)));
     }

    public List<Event> findAll() {
        return jdbcTemplate.query("SELECT  * FROM events ORDER BY id", (rs, rowNum) -> new Event(
            rs.getLong("id"),
            rs.getString("name"),
            rs.getString("venue"),
            rs.getTimestamp("starts_at").toLocalDateTime()
        ));
    }

    public Optional<Event> findById(Long id) {
        List<Event> events = jdbcTemplate.query(
            "SELECT * FROM events WHERE id = ?",
            ps -> ps.setLong(1, id),
            (rs, rowNum) -> new Event(
                rs.getLong("id"),
                rs.getString("name"),
                rs.getString("venue"),
                rs.getTimestamp("starts_at").toLocalDateTime()
            )
        );
        return events.stream().findFirst();
    }

    public boolean existsById(Long id) {
        Integer count = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM events WHERE id = ?",
            Integer.class,
            id
        );
        return count != null && count > 0;
    }

    public Event save(Event event) {
      if (event.getId() == null){
        Long Id = jdbcTemplate.queryForObject(
            "INSERT INTO events (name, venue, starts_at) VALUES (?, ?, ?) RETURNING id",
            Long.class,
            event.getName(),
            event.getVenue(),
            Timestamp.valueOf(event.getStartsAt())
        );
        return new Event(Id, event.getName(), event.getVenue(), event.getStartsAt());
      }


        jdbcTemplate.update(
            "UPDATE events SET name = ?, venue = ?, starts_at = ? WHERE id = ?",
            event.getName(),
            event.getVenue(),
            Timestamp.valueOf(event.getStartsAt()),
            event.getId()
        );
        return event;
    }

    public void deleteById(Long id) {
        jdbcTemplate.update("DELETE FROM events WHERE id = ?", id);
    }
}

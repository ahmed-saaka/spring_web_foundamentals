package com.frontline.tickets.repository;

import com.frontline.tickets.model.TicketType;
import org.springframework.stereotype.Repository;


import java.util.List;

import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;


@Repository
public class TicketTypeRepository {
  
    private final JdbcTemplate jdbcTemplate;



    public TicketTypeRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
     //   save(new TicketType(null, 1L, "General admission", new BigDecimal("150.00"), 500));
      //  save(new TicketType(null, 1L, "Early bird", new BigDecimal("100.00"), 50));
       // save(new TicketType(null, 2L, "Conference pass", new BigDecimal("300.00"), 5));
    }

    public List<TicketType> findAll() {
        return jdbcTemplate.query("SELECT * from ticket_types ORDER BY id", (rs, rowNum) -> new TicketType(
            rs.getLong("id"),
            rs.getLong("event_id"),
            rs.getString("name"),
            rs.getBigDecimal("price"),
            rs.getInt("capacity"),
            rs.getInt("claimed_count")
        ));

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
          eventId
        );
          
    }

    public Optional<TicketType> findById(Long id){
    
        List <TicketType> tickettypes = jdbcTemplate.query("SELECt * from ticket_types where id = ?", (rs, rowNum) -> new TicketType(
            rs.getLong("id"),
            rs.getLong("event_id"),
            rs.getString("name"),
            rs.getBigDecimal("price"),
            rs.getInt("capacity"),
            rs.getInt("claimed_count")
         ),
       id
        
        );
        return tickettypes.stream().findFirst();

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
                t.getClaimedCount()
        );

        return new TicketType(
                id,
                t.getEventId(),
                t.getName(),
                t.getPrice(),
                t.getCapacity(),
                t.getClaimedCount()
        );
    }

    jdbcTemplate.update(
            "UPDATE ticket_types SET event_id = ?, name = ?, price = ?, capacity = ? WHERE id = ?",
            t.getEventId(),
            t.getName(),
            t.getPrice(),
            t.getCapacity(),
            t.getId()
    );

    return t;
}

    public void deleteById(Long id) {
        jdbcTemplate.update("DELETE FROM ticket_types WHERE id = ?", id);
    }
}

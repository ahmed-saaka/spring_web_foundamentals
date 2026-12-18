package com.frontline.tickets;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.endsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// The current contract for events. These tests must stay green.
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class EventApiTest {

    @Autowired
    private MockMvc mockMvc;

    private static final String BODY = "{\"name\":\"Afrobeats Live\",\"venue\":\"Cape Coast Castle grounds\",\"startsAt\":\"2027-03-06T18:00:00\"}";

    @Test
    void listsEvents() throws Exception {
        mockMvc.perform(get("/api/events"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].name").value("Highlife Night"));
    }

    @Test
    void createsAnEvent() throws Exception {
        mockMvc.perform(post("/api/events").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/api/events/3")))
                .andExpect(jsonPath("$.venue").value("Cape Coast Castle grounds"));
    }

    @Test
    void updatesAnEvent() throws Exception {
        mockMvc.perform(put("/api/events/2").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(2))
                .andExpect(jsonPath("$.name").value("Afrobeats Live"));
    }

    @Test
    void deletesAnEvent() throws Exception {
        mockMvc.perform(delete("/api/events/2")).andExpect(status().isNoContent());
        mockMvc.perform(get("/api/events/2")).andExpect(status().isNotFound());
    }

    @Test
    void rejectsAnInvalidEvent() throws Exception {
        mockMvc.perform(post("/api/events").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"\",\"venue\":\"Accra\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.name").exists())
                .andExpect(jsonPath("$.fields.startsAt").exists());
    }

    @Test
    void returnsNotFoundWhenDeletingAnUnknownEvent() throws Exception {
        mockMvc.perform(delete("/api/events/999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void preventsDeletingAnEventWithExistingClaims() throws Exception {
        mockMvc.perform(post("/api/events/2/claims")
                .header("Idempotency-Key", "event-delete-protection-001")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"ticketTypeId\":3,\"buyerId\":\"buyer-001\",\"quantity\":1}"))
                .andExpect(status().isCreated());

        mockMvc.perform(delete("/api/events/2"))
                .andExpect(status().isConflict());

        mockMvc.perform(get("/api/events/2"))
                .andExpect(status().isOk());
    }

    @Test
    void rejectsEventWhenNameExceedsMaximumLength() throws Exception {
        String longName = "N".repeat(151);
        String requestBody = """
                {
                    "name": "%s",
                    "venue": "Accra Sports Stadium",
                    "startsAt": "2027-03-06T18:00:00"
                }
                """.formatted(longName);

        mockMvc.perform(post("/api/events")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsEventWhenVenueExceedsMaximumLength() throws Exception {
        String longVenue = "V".repeat(201);
        String requestBody = """
                {
                    "name": "Afrobeats Live",
                    "venue": "%s",
                    "startsAt": "2027-03-06T18:00:00"
                }
                """.formatted(longVenue);

        mockMvc.perform(post("/api/events")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isBadRequest());
    }
}


package com.frontline.tickets;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class TicketClaimApiTest {

    @Autowired
    private MockMvc mockMvc;

    private static final String CLAIM_BODY =
            "{\"ticketTypeId\":2,\"buyerId\":\"buyer-001\",\"quantity\":1}";

    @Test
    void successfullyClaimsTickets() throws Exception {
        mockMvc.perform(post("/api/events/1/claims")
                        .header("Idempotency-Key", "claim-test-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CLAIM_BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.claimId").isNumber())
                .andExpect(header().exists("Location"))
                .andExpect(header().string("Location",
                        org.hamcrest.Matchers.containsString("/api/events/1/claims/")))
                .andExpect(jsonPath("$.eventId").value(1))
                .andExpect(jsonPath("$.ticketTypeId").value(2))
                .andExpect(jsonPath("$.buyerId").value("buyer-001"))
                .andExpect(jsonPath("$.quantity").value(1));
    }

    @Test
    void returnsExistingClaimWhenSameIdempotencyKeyIsReused() throws Exception {
        MvcResult firstResult = mockMvc.perform(post("/api/events/1/claims")
                        .header("Idempotency-Key", "claim-retry-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CLAIM_BODY))
                .andExpect(status().isCreated())
                .andReturn();

        String firstResponse = firstResult.getResponse().getContentAsString();

        mockMvc.perform(post("/api/events/1/claims")
                        .header("Idempotency-Key", "claim-retry-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CLAIM_BODY))
                .andExpect(status().isCreated())
                .andExpect(content().json(firstResponse));
    }

    @Test
    void rejectsClaimWhenTicketsAreSoldOut() throws Exception {
        String firstClaim =
                "{\"ticketTypeId\":3,\"buyerId\":\"buyer-001\",\"quantity\":5}";

        String secondClaim =
                "{\"ticketTypeId\":3,\"buyerId\":\"buyer-002\",\"quantity\":1}";

        mockMvc.perform(post("/api/events/2/claims")
                        .header("Idempotency-Key", "claim-sold-out-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(firstClaim))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/events/2/claims")
                        .header("Idempotency-Key", "claim-sold-out-002")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(secondClaim))
                .andExpect(status().isConflict());
    }

    @Test
    void preventsOversellingWhenTwoCustomersClaimAtTheSameTime() throws Exception {
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            Future<Integer> firstClaim = executor.submit(() -> {
                ready.countDown();
                start.await();

                return mockMvc.perform(post("/api/events/2/claims")
                                .header("Idempotency-Key", "concurrent-claim-001")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"ticketTypeId\":3,\"buyerId\":\"buyer-A\",\"quantity\":4}"))
                        .andReturn()
                        .getResponse()
                        .getStatus();
            });

            Future<Integer> secondClaim = executor.submit(() -> {
                ready.countDown();
                start.await();

                return mockMvc.perform(post("/api/events/2/claims")
                                .header("Idempotency-Key", "concurrent-claim-002")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"ticketTypeId\":3,\"buyerId\":\"buyer-B\",\"quantity\":4}"))
                        .andReturn()
                        .getResponse()
                        .getStatus();
            });

            assertTrue(ready.await(5, TimeUnit.SECONDS),
                    "Both requests should be ready");

            start.countDown();

            int firstStatus = firstClaim.get(15, TimeUnit.SECONDS);
            int secondStatus = secondClaim.get(15, TimeUnit.SECONDS);

            assertTrue(
                    (firstStatus == 201 && secondStatus == 409)
                    || (firstStatus == 409 && secondStatus == 201),
                    "One claim should succeed and the other should receive HTTP 409"
            );

            mockMvc.perform(get("/api/events/2/ticket-types/3/availability"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.claimedCount").value(4))
                    .andExpect(jsonPath("$.availableCount").value(1));

        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void rejectsInvalidClaimQuantity() throws Exception {
        String invalidBody =
                "{\"ticketTypeId\":2,\"buyerId\":\"buyer-001\",\"quantity\":11}";

        mockMvc.perform(post("/api/events/1/claims")
                        .header("Idempotency-Key", "claim-invalid-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.quantity").exists());
    }

    @Test
    void rejectsClaimForUnknownEvent() throws Exception {
        mockMvc.perform(post("/api/events/99/claims")
                        .header("Idempotency-Key", "claim-unknown-event-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CLAIM_BODY))
                .andExpect(status().isNotFound());
    }

    @Test
    void rejectsClaimWhenIdempotencyKeyIsMissing() throws Exception {
        mockMvc.perform(post("/api/events/1/claims")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CLAIM_BODY))
                .andExpect(status().isBadRequest());
    }
}

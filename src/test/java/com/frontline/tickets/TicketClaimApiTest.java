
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class TicketClaimApiTest {

    @Autowired
    private MockMvc mockMvc;

    private static final String CLAIM_BODY = "{\"ticketTypeId\":2,\"buyerId\":\"buyer-001\",\"quantity\":1}";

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
    void successfullyRetrievesExistingClaim() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/events/1/claims")
                .header("Idempotency-Key", "claim-get-test-001")
                .contentType(MediaType.APPLICATION_JSON)
                .content(CLAIM_BODY))
                .andExpect(status().isCreated())
                .andReturn();

        String location = result.getResponse().getHeader("Location");

        mockMvc.perform(get(location))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.claimId").isNumber())
                .andExpect(jsonPath("$.eventId").value(1))
                .andExpect(jsonPath("$.ticketTypeId").value(2))
                .andExpect(jsonPath("$.buyerId").value("buyer-001"))
                .andExpect(jsonPath("$.quantity").value(1));
    }

    @Test
    void returnsNotFoundWhenClaimBelongsToAnotherEvent() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/events/1/claims")
                .header("Idempotency-Key", "claim-wrong-event-get-001")
                .contentType(MediaType.APPLICATION_JSON)
                .content(CLAIM_BODY))
                .andExpect(status().isCreated())
                .andReturn();

        String location = result.getResponse().getHeader("Location");

        String claimId = location.substring(location.lastIndexOf("/") + 1);

        mockMvc.perform(get("/api/events/2/claims/" + claimId))
                .andExpect(status().isNotFound());
    }

    @Test
    void returnsNotFoundWhenClaimDoesNotExist() throws Exception {
        mockMvc.perform(get("/api/events/1/claims/999999"))
                .andExpect(status().isNotFound());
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

        mockMvc.perform(get("/api/events/1/ticket-types/2/availability"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.claimedCount").value(1));
    }

    @Test
    void returnsSameClaimWhenTwoRequestsUseSameKeyAtTheSameTime() throws Exception {
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            Future<MvcResult> firstRequest = executor.submit(() -> {
                ready.countDown();
                start.await();

                return mockMvc.perform(post("/api/events/1/claims")
                        .header("Idempotency-Key", "same-key-concurrent-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CLAIM_BODY))
                        .andReturn();
            });

            Future<MvcResult> secondRequest = executor.submit(() -> {
                ready.countDown();
                start.await();

                return mockMvc.perform(post("/api/events/1/claims")
                        .header("Idempotency-Key", "same-key-concurrent-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CLAIM_BODY))
                        .andReturn();
            });

            assertTrue(ready.await(5, TimeUnit.SECONDS),
                    "Both requests should be ready");

            start.countDown();

            MvcResult firstResult = firstRequest.get(15, TimeUnit.SECONDS);
            MvcResult secondResult = secondRequest.get(15, TimeUnit.SECONDS);

            assertEquals(201, firstResult.getResponse().getStatus());
            assertEquals(201, secondResult.getResponse().getStatus());

            assertEquals(
                    firstResult.getResponse().getContentAsString(),
                    secondResult.getResponse().getContentAsString(),
                    "Both requests should return the same claim");

            mockMvc.perform(get("/api/events/1/ticket-types/2/availability"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.claimedCount").value(1));

        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void rejectsSameKeyWithDifferentQuantity() throws Exception {
        mockMvc.perform(post("/api/events/1/claims")
                .header("Idempotency-Key", "claim-different-quantity")
                .contentType(MediaType.APPLICATION_JSON)
                .content(CLAIM_BODY))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/events/1/claims")
                .header("Idempotency-Key", "claim-different-quantity")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"ticketTypeId\":2,\"buyerId\":\"buyer-001\",\"quantity\":2}"))
                .andExpect(status().isConflict());

        mockMvc.perform(get("/api/events/1/ticket-types/2/availability"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.claimedCount").value(1));
    }

    @Test
    void rejectsSameKeyWithDifferentBuyer() throws Exception {
        mockMvc.perform(post("/api/events/1/claims")
                .header("Idempotency-Key", "claim-different-buyer")
                .contentType(MediaType.APPLICATION_JSON)
                .content(CLAIM_BODY))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/events/1/claims")
                .header("Idempotency-Key", "claim-different-buyer")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"ticketTypeId\":2,\"buyerId\":\"buyer-002\",\"quantity\":1}"))
                .andExpect(status().isConflict());

        mockMvc.perform(get("/api/events/1/ticket-types/2/availability"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.claimedCount").value(1));
    }

    @Test
    void rejectsSameKeyWithDifferentTicketType() throws Exception {
        mockMvc.perform(post("/api/events/1/claims")
                .header("Idempotency-Key", "claim-different-type")
                .contentType(MediaType.APPLICATION_JSON)
                .content(CLAIM_BODY))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/events/1/claims")
                .header("Idempotency-Key", "claim-different-type")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"ticketTypeId\":1,\"buyerId\":\"buyer-001\",\"quantity\":1}"))
                .andExpect(status().isConflict());

        mockMvc.perform(get("/api/events/1/ticket-types/1/availability"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.claimedCount").value(0));
    }

    @Test
    void createsNewClaimWhenDifferentIdempotencyKeyIsUsed() throws Exception {
        mockMvc.perform(post("/api/events/1/claims")
                .header("Idempotency-Key", "claim-new-key-001")
                .contentType(MediaType.APPLICATION_JSON)
                .content(CLAIM_BODY))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/events/1/claims")
                .header("Idempotency-Key", "claim-new-key-002")
                .contentType(MediaType.APPLICATION_JSON)
                .content(CLAIM_BODY))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/events/1/ticket-types/2/availability"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.claimedCount").value(2));
    }

    @Test
    void rejectsClaimWhenTicketsAreSoldOut() throws Exception {
        String firstClaim = "{\"ticketTypeId\":3,\"buyerId\":\"buyer-001\",\"quantity\":5}";

        String secondClaim = "{\"ticketTypeId\":3,\"buyerId\":\"buyer-002\",\"quantity\":1}";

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
                    "One claim should succeed and the other should receive HTTP 409");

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
        String invalidBody = "{\"ticketTypeId\":2,\"buyerId\":\"buyer-001\",\"quantity\":11}";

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
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message")
                        .value("Required request header is missing: Idempotency-Key"))
                .andExpect(jsonPath("$.fields").exists());
    }

    @Test
    void rejectsClaimForUnknownTicketType() throws Exception {
        String requestBody = "{\"ticketTypeId\":999,\"buyerId\":\"buyer-001\",\"quantity\":1}";

        mockMvc.perform(post("/api/events/1/claims")
                .header("Idempotency-Key", "claim-unknown-ticket-type")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isNotFound());
    }

    @Test
    void rejectsTicketTypeThatBelongsToAnotherEvent() throws Exception {
        String requestBody = "{\"ticketTypeId\":3,\"buyerId\":\"buyer-001\",\"quantity\":1}";

        mockMvc.perform(post("/api/events/1/claims")
                .header("Idempotency-Key", "claim-wrong-event-ticket-type")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isNotFound());
    }

    @Test
    void rejectsClaimWhenIdempotencyKeyExceedsMaximumLength() throws Exception {
        String longKey = "k".repeat(256);

        mockMvc.perform(post("/api/events/1/claims")
                .header("Idempotency-Key", longKey)
                .contentType(MediaType.APPLICATION_JSON)
                .content(CLAIM_BODY))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsClaimWhenIdempotencyKeyIsBlank() throws Exception {
        mockMvc.perform(post("/api/events/1/claims")
                .header("Idempotency-Key", "   ")
                .contentType(MediaType.APPLICATION_JSON)
                .content(CLAIM_BODY))
                .andExpect(status().isBadRequest());
    }

}

package com.kbase.queue.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.Instant;
import java.util.UUID;

/** Enqueued demo background job — serialized into a Redis Stream entry via Redisson's {@code JsonJacksonCodec}. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record DemoJobPayload(UUID jobId, Long requestedByUserId, String note, long enqueuedAtEpochMs) {

    public static DemoJobPayload create(Long requestedByUserId, String note) {
        return new DemoJobPayload(
                UUID.randomUUID(),
                requestedByUserId,
                note != null ? note : "",
                Instant.now().toEpochMilli());
    }
}

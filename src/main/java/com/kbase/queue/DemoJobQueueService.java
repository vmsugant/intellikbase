package com.kbase.queue;

import com.kbase.queue.config.KbaseQueueProperties;
import com.kbase.queue.dto.DemoJobPayload;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RedissonClient;
import org.redisson.api.stream.StreamAddArgs;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "kbase-queue", name = "enabled", havingValue = "true")
public class DemoJobQueueService {

    private final RedissonClient redissonQueueClient;
    private final KbaseQueueProperties queueProperties;

    public UUID enqueueDemo(Long requestedByUserId, String note) {
        DemoJobPayload payload = DemoJobPayload.create(requestedByUserId, note);
        var stream = redissonQueueClient.<String, DemoJobPayload>getStream(queueProperties.demoStreamKey());
        stream.add(StreamAddArgs.entry(DemoJobQueueConstants.PAYLOAD_FIELD, payload));
        log.info("Enqueued demo job jobId={} stream={}", payload.jobId(), queueProperties.demoStreamKey());
        return payload.jobId();
    }
}

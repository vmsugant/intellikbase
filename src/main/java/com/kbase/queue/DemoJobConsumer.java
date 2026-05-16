package com.kbase.queue;

import com.kbase.queue.config.KbaseQueueProperties;
import com.kbase.queue.dto.DemoJobPayload;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.PendingEntry;
import org.redisson.api.RStream;
import org.redisson.api.RedissonClient;
import org.redisson.api.StreamMessageId;
import org.redisson.api.stream.StreamCreateGroupArgs;
import org.redisson.api.stream.StreamReadGroupArgs;
import org.redisson.client.RedisBusyException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Redis Streams consumer using Redisson (system42-style): poll new messages, separate pending sweep with claim,
 * {@code ack} + {@code remove} after processing to bound stream size.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "kbase-queue", name = "enabled", havingValue = "true")
public class DemoJobConsumer {

    private static final int DEMO_WORK_SECONDS = 5;

    private final RedissonClient redissonQueueClient;
    private final KbaseQueueProperties queueProperties;

    private String consumerName;

    @PostConstruct
    void registerGroupAndConsumer() throws UnknownHostException {
        consumerName = InetAddress.getLocalHost().getHostName() + "-" + ProcessHandle.current().pid();
        RStream<String, DemoJobPayload> stream =
                redissonQueueClient.getStream(queueProperties.demoStreamKey());
        try {
            stream.createGroup(StreamCreateGroupArgs.name(queueProperties.demoConsumerGroup()).makeStream());
            log.info("Created consumer group {} on stream {}", queueProperties.demoConsumerGroup(), stream.getName());
        } catch (RedisBusyException e) {
            log.info("Consumer group {} already exists on stream {}", queueProperties.demoConsumerGroup(), stream.getName());
        }
        try {
            stream.createConsumer(queueProperties.demoConsumerGroup(), consumerName);
            log.info("Registered stream consumer {}", consumerName);
        } catch (Exception e) {
            log.warn("Could not register consumer {} (may already exist): {}", consumerName, e.getMessage());
        }
    }

    @PreDestroy
    void removeConsumerRegistration() {
        if (consumerName == null) {
            return;
        }
        try {
            RStream<?, ?> stream = redissonQueueClient.getStream(queueProperties.demoStreamKey());
            stream.removeConsumer(queueProperties.demoStreamKey(), consumerName);
        } catch (Exception e) {
            log.debug("removeConsumer optional cleanup: {}", e.getMessage());
        }
    }

    @Scheduled(fixedDelayString = "${kbase-queue.consumer.poll-new-messages-ms}")
    public void consumeNewMessages() throws UnknownHostException {
        KbaseQueueProperties.Consumer c = queueProperties.getConsumer();
        RStream<String, DemoJobPayload> stream =
                redissonQueueClient.getStream(queueProperties.demoStreamKey());
        StreamReadGroupArgs args = StreamReadGroupArgs.neverDelivered()
                .timeout(Duration.ofSeconds(c.getMessageWaitTimeSec()))
                .count(c.getMessageBatchSize());
        Map<StreamMessageId, Map<String, DemoJobPayload>> messages =
                stream.readGroup(queueProperties.demoConsumerGroup(), consumerName, args);
        if (messages == null || messages.isEmpty()) {
            return;
        }
        for (Map.Entry<StreamMessageId, Map<String, DemoJobPayload>> entry : messages.entrySet()) {
            DemoJobPayload payload = entry.getValue().get(DemoJobQueueConstants.PAYLOAD_FIELD);
            if (payload == null) {
                log.warn("Skipping stream entry without payload field msgId={}", entry.getKey());
                continue;
            }
            processOne(stream, entry.getKey(), payload);
        }
    }

    @Scheduled(fixedDelayString = "${kbase-queue.consumer.poll-pending-messages-ms}")
    public void consumePendingMessages() throws UnknownHostException {
        KbaseQueueProperties.Consumer c = queueProperties.getConsumer();
        RStream<String, DemoJobPayload> stream =
                redissonQueueClient.getStream(queueProperties.demoStreamKey());
        List<PendingEntry> pending = stream.listPending(
                queueProperties.demoConsumerGroup(),
                StreamMessageId.MIN,
                StreamMessageId.MAX,
                c.getPendingIdleSec(),
                TimeUnit.SECONDS,
                c.getPendingBatchSize());
        if (pending == null || pending.isEmpty()) {
            return;
        }
        StreamMessageId[] ids =
                pending.stream().map(PendingEntry::getId).toList().toArray(StreamMessageId[]::new);
        Map<StreamMessageId, Map<String, DemoJobPayload>> claimed = stream.claim(
                queueProperties.demoStreamKey(),
                consumerName,
                c.getPendingIdleSec(),
                TimeUnit.SECONDS,
                ids);
        if (claimed == null || claimed.isEmpty()) {
            return;
        }
        for (Map.Entry<StreamMessageId, Map<String, DemoJobPayload>> entry : claimed.entrySet()) {
            DemoJobPayload payload = entry.getValue().get(DemoJobQueueConstants.PAYLOAD_FIELD);
            if (payload == null) {
                continue;
            }
            long deliveries =
                    pending.stream().filter(p -> p.getId().equals(entry.getKey())).findFirst()
                            .map(PendingEntry::getLastTimeDelivered).orElse(0L);
            if (deliveries - 1 >= c.getMaxRetries()) {
                log.warn(
                        "Max retries exceeded for demo job jobId={} msgId={} — ack and drop",
                        payload.jobId(),
                        entry.getKey());
                ackAndRemove(stream, entry.getKey());
                continue;
            }
            log.info("Retrying pending demo job jobId={} msgId={} deliveries={}", payload.jobId(), entry.getKey(), deliveries);
            processOne(stream, entry.getKey(), payload);
        }
    }

    private void processOne(RStream<String, DemoJobPayload> stream, StreamMessageId id, DemoJobPayload payload) {
        log.info(
                "Demo job START jobId={} userId={} msgId={} (sleep {}s)",
                payload.jobId(),
                payload.requestedByUserId(),
                id,
                DEMO_WORK_SECONDS);
        try {
            Thread.sleep(DEMO_WORK_SECONDS * 1000L);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("Demo job interrupted jobId={}", payload.jobId());
            return;
        }
        log.info("Demo job DONE jobId={} msgId={}", payload.jobId(), id);
        ackAndRemove(stream, id);
    }

    private void ackAndRemove(RStream<String, DemoJobPayload> stream, StreamMessageId id) {
        stream.ack(queueProperties.demoConsumerGroup(), id);
        stream.removeAsync(id);
        log.debug("Acknowledged and removed msgId={} from stream {}", id, stream.getName());
    }
}

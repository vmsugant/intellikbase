package com.kbase.queue.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Redis Streams job queue (Redisson), bound from {@code kbase-queue.*}. Default values are defined in
 * {@code application.yml} only — not on these fields.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "kbase-queue")
public class KbaseQueueProperties {

    private boolean enabled;

    private final Consumer consumer = new Consumer();
    private final Redis redis = new Redis();

    /**
     * Suffix for stream / consumer group names so shared Redis instances do not collide.
     */
    private String envSuffix;

    public String demoStreamKey() {
        return "kbase-demo-jobs-" + envSuffix;
    }

    public String demoConsumerGroup() {
        return "kbase-demo-jobs-" + envSuffix;
    }

    @Getter
    @Setter
    public static class Consumer {
        /** Block up to this many seconds waiting for new messages per poll. */
        private int messageWaitTimeSec;
        /** Max messages to read per poll. */
        private int messageBatchSize;
        /** Pending entries idle at least this many seconds before {@code listPending} returns them. */
        private int pendingIdleSec;
        /** Max pending entries to fetch per sweep. */
        private int pendingBatchSize;
        private int maxRetries;
        /** Fixed delay between new-message polls (ms). */
        private long pollNewMessagesMs;
        /** Fixed delay between pending-message sweeps (ms). */
        private long pollPendingMessagesMs;
    }

    @Getter
    @Setter
    public static class Redis {
        private String host;
        private int port;
        private String password;
        private int connectionPoolSize;
        private int connectionMinimumIdleSize;
        private int connectTimeoutMs;
        private int retryAttempts;
    }
}

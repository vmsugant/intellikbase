package com.kbase.kafka.event;

import java.time.Instant;

/**
 * Published to the "article-events" topic when an article is deleted.
 * Immutable record — serialized as JSON by the Kafka producer.
 */
public record ArticleDeletedEvent(
        Long articleId,
        String articleTitle,
        Long deletedByUserId,
        Instant deletedAt
) {}

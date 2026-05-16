package com.kbase.kafka;

import com.kbase.kafka.event.ArticleDeletedEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Consumes events from the "article-events" topic.
 *
 * In a real system this could be a separate microservice entirely —
 * running in its own process, with its own consumer group ID, reacting
 * to events without the producer (ArticleService) knowing it exists.
 *
 * For this learning exercise, producer and consumer live in the same app
 * to demonstrate the full round-trip: delete → Kafka → consumer reacts.
 */
@Slf4j
@Component
public class ArticleEventConsumer {

    @KafkaListener(topics = KafkaTopicConfig.ARTICLE_EVENTS_TOPIC, groupId = "kbase-consumers")
    public void onArticleDeleted(ArticleDeletedEvent event) {
        log.info("[AUDIT] Article deleted — id={} title=\"{}\" deletedBy=userId:{} at={}",
                event.articleId(),
                event.articleTitle(),
                event.deletedByUserId(),
                event.deletedAt());

        // In production this is where you'd:
        //   - Remove the article from a search index
        //   - Write a row to an audit_log table
        //   - Send a notification to the article owner
        //   - Fan out to other downstream services
    }
}

package com.kbase.kafka;

import com.kbase.kafka.event.ArticleDeletedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class ArticleEventProducer {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public void publishDeleted(ArticleDeletedEvent event) {
        kafkaTemplate.send(KafkaTopicConfig.ARTICLE_EVENTS_TOPIC, String.valueOf(event.articleId()), event)
                .whenComplete((result, ex) -> {
                    if (ex != null) {
                        log.error("Failed to publish ArticleDeletedEvent for articleId={}: {}", event.articleId(), ex.getMessage());
                    } else {
                        log.info("Published ArticleDeletedEvent: articleId={} partition={} offset={}",
                                event.articleId(),
                                result.getRecordMetadata().partition(),
                                result.getRecordMetadata().offset());
                    }
                });
    }
}

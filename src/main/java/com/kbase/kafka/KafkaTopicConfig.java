package com.kbase.kafka;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

/**
 * Declares Kafka topics as beans. Spring Boot's KafkaAdmin picks these up
 * and creates the topics on the broker at startup if they don't exist yet.
 */
@Configuration
public class KafkaTopicConfig {

    public static final String ARTICLE_EVENTS_TOPIC = "article-events";

    @Bean
    public NewTopic articleEventsTopic() {
        return TopicBuilder.name(ARTICLE_EVENTS_TOPIC)
                .partitions(1)
                .replicas(1)
                .build();
    }
}

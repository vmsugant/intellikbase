package com.kbase.queue.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kbase.queue.dto.DemoJobPayload;
import org.redisson.Redisson;
import org.redisson.api.RedissonClient;
import org.redisson.codec.TypedJsonJacksonCodec;
import org.redisson.config.Config;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

/**
 * Single non-static {@link RedissonClient} for the job queue layer (cleaner for tests than a static holder).
 */
@Configuration
@ConditionalOnProperty(prefix = "kbase-queue", name = "enabled", havingValue = "true")
public class RedissonQueueConfig {

    @Bean(destroyMethod = "shutdown")
    RedissonClient redissonQueueClient(KbaseQueueProperties props, ObjectMapper objectMapper) {
        KbaseQueueProperties.Redis r = props.getRedis();
        Config config = new Config();
        var single = config.useSingleServer().setAddress("redis://" + r.getHost() + ":" + r.getPort());
        if (StringUtils.hasText(r.getPassword())) {
            single.setPassword(r.getPassword());
        }
        single.setConnectionPoolSize(r.getConnectionPoolSize());
        single.setConnectionMinimumIdleSize(r.getConnectionMinimumIdleSize());
        single.setConnectTimeout(r.getConnectTimeoutMs());
        single.setRetryAttempts(r.getRetryAttempts());
        // Stream field map is Map<String, V>; without explicit V, JsonJacksonCodec decodes values as Object and
        // Jackson may expect @class for polymorphic typing. Bind values to DemoJobPayload (matches our single field).
        config.setCodec(new TypedJsonJacksonCodec(String.class, DemoJobPayload.class, objectMapper));
        return Redisson.create(config);
    }
}

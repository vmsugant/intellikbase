package com.kbase.dev;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import lombok.RequiredArgsConstructor;

/**
 * Runs once per app start when profile {@code local} and {@code kbase.seed.enabled=true}. Idempotent inserts
 * (user, folders, articles from {@code kbase.seed.articles-file}) via {@link LocalDevDataSeedService}.
 */
@Component
@Profile("local")
@ConditionalOnProperty(prefix = "kbase.seed", name = "enabled", havingValue = "true")
@Order(1_000)
@RequiredArgsConstructor
public class LocalDevDataSeeder implements ApplicationRunner {

    private final LocalDevDataSeedService seedService;

    @Override
    public void run(ApplicationArguments args) {
        seedService.seedIfNeeded();
    }
}

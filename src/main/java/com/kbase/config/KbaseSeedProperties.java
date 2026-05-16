package com.kbase.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import lombok.Getter;
import lombok.Setter;

@ConfigurationProperties(prefix = "kbase.seed")
@Getter
@Setter
public class KbaseSeedProperties {

    /** When true (typically `local` profile only), {@link com.kbase.dev.LocalDevDataSeeder} runs. */
    private boolean enabled = false;

    /** Demo user email; insert-if-not-exists on {@code email} (case-insensitive lookup). */
    private String demoEmail = "seed@kbase.local";

    /** Plain-text password for demo user (dev only — never enable seed in prod). */
    private String demoPassword = "change-me";

    /** Stable folder name for seeded content (per demo user); used when a JSON row omits {@code folderName}. */
    private String folderName = "Getting started";

    /**
     * Spring resource location for a JSON array of article seed rows ({@code title}, {@code content}, optional
     * {@code folderName}, optional {@code tags}). Examples: {@code classpath:seed/local-articles.json},
     * {@code file:${user.home}/kbase-local-articles.json}.
     */
    private String articlesFile = "classpath:seed/local-articles.json";
}

package com.kbase;

import com.kbase.config.KbaseSeedProperties;
import com.kbase.queue.config.KbaseQueueProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@EnableConfigurationProperties({KbaseSeedProperties.class, KbaseQueueProperties.class})
public class KbaseApplication {

    public static void main(String[] args) {
        SpringApplication.run(KbaseApplication.class, args);
    }
}

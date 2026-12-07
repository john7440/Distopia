package fr.fms.Distopia.config;

import org.springframework.boot.autoconfigure.mongo.MongoClientSettingsBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.TimeUnit;

/**
 * MongoDB client configuration
 * <p>
 * MongoDB only stores the import log: when it is down, the application must keep working.
 * A short server selection timeout makes a failed write give up after a few seconds
 * instead of the 30 seconds of the driver default
 */
@Configuration
public class MongoConfig {

    static final long SERVER_SELECTION_TIMEOUT_SECONDS = 3;

    /**
     * Shortens the time the driver waits for an available MongoDB server
     *
     * @return the customizer applied to the auto-configured MongoDB client
     */
    @Bean
    public MongoClientSettingsBuilderCustomizer serverSelectionTimeout() {
        return builder -> builder.applyToClusterSettings(cluster ->
                cluster.serverSelectionTimeout(SERVER_SELECTION_TIMEOUT_SECONDS, TimeUnit.SECONDS));
    }
}

package com.toonlira.infrastructure.config;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.mongo.MongoConnectionDetails;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.mongodb.MongoDatabaseFactory;
import org.springframework.data.mongodb.MongoTransactionManager;
import org.springframework.data.mongodb.config.AbstractMongoClientConfiguration;
import org.springframework.data.mongodb.config.EnableMongoAuditing;
import org.springframework.data.mongodb.core.convert.MongoCustomConversions;

import com.toonlira.infrastructure.persistence.mongo.converter.LocalizedStringMongoConverters;
import com.mongodb.ConnectionString;
import com.mongodb.MongoClientSettings;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;

@Configuration
@EnableMongoAuditing
public class MongoConfiguration extends AbstractMongoClientConfiguration {
    private final ConnectionString connectionString;

    public MongoConfiguration(@Value("${spring.data.mongodb.uri}") String mongoUri,
                              ObjectProvider<MongoConnectionDetails> connectionDetails) {
        this.connectionString = Optional.ofNullable(connectionDetails.getIfAvailable())
                .map(MongoConnectionDetails::getConnectionString)
                .orElseGet(() -> new ConnectionString(mongoUri));
    }

    @Override
    protected String getDatabaseName() {
        return connectionString.getDatabase();
    }

    @Override
    @Bean
    public MongoClient mongoClient() {
        MongoClientSettings mongoClientSettings = MongoClientSettings.builder()
                .applyConnectionString(connectionString)
                .applyToSocketSettings(builder -> builder
                        .connectTimeout(10, TimeUnit.SECONDS)
                        .readTimeout(10, TimeUnit.SECONDS))
                .applyToClusterSettings(builder -> builder
                        .serverSelectionTimeout(10, TimeUnit.SECONDS))
                .retryWrites(true)
                .build();

        return MongoClients.create(mongoClientSettings);
    }

    /**
     * Habilita transações multi-documento no MongoDB. Requer que o deployment
     * seja um replica set (docker-compose usa {@code --replSet rs0};
     * TestContainers {@code MongoDBContainer} já sobe como replica set de nó
     * único). Bean nomeado {@code mongoTransactionManager} — use cases que
     * escrevem no Mongo qualificam via {@code @Transactional("mongoTransactionManager")}.
     */
    @Bean
    MongoTransactionManager mongoTransactionManager(MongoDatabaseFactory dbFactory) {
        return new MongoTransactionManager(dbFactory);
    }

    /**
     * Flipped by {@link #customConversions()} or by test configurations that
     * provide their own {@link MongoCustomConversions} bean (e.g.
     * {@code MongoTestContainerConfig#mongoCustomConversions}). Verified
     * after context refresh.
     */
    public static volatile boolean localizedStringConvertersRegistered = false;

    @Override
    @Bean
    public MongoCustomConversions customConversions() {
        var conversions = new MongoCustomConversions(List.of(
                new LocalizedStringMongoConverters.LocalizedStringWriter(),
                new LocalizedStringMongoConverters.LocalizedStringReader(),
                new LocalizedStringMongoConverters.LocalizedStringListWriter(),
                new LocalizedStringMongoConverters.LocalizedStringListReader()
        ));

        localizedStringConvertersRegistered = true;

        return conversions;
    }

    /**
     * Fail-fast startup guard: ensures bean factory invoked
     * {@link #customConversions()} and registered LocalizedString converters.
     * Without these, Spring Data Mongo would silently serialize
     * {@code LocalizedString} as {@code {"values": {...}}} instead of the
     * expected flat document — corrupting data while leaving boot apparently
     * healthy.
     *
     * <p>Runs at {@link ContextRefreshedEvent} (após todos beans wired) — não
     * @PostConstruct, pois @Bean factory methods do mesmo @Configuration
     * podem não ter sido invocados quando @PostConstruct dispara.
     */
    @EventListener(ContextRefreshedEvent.class)
    void verifyLocalizedStringConvertersRegistered() {
        if (!localizedStringConvertersRegistered) {
            throw new IllegalStateException(
                    "LocalizedString Mongo converters not registered — re-add to MongoConfiguration#customConversions()."
            );
        }
    }
}

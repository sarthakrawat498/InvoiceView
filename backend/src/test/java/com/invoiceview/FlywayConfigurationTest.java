package com.invoiceview;

import javax.sql.DataSource;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration;
import org.springframework.boot.flyway.autoconfigure.FlywayMigrationStrategy;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class FlywayConfigurationTest {

    @Test
    void initializesFlywayWithTheDefaultMigrationLocation() {
        AtomicReference<Flyway> migrated = new AtomicReference<>();
        FlywayMigrationStrategy strategy = migrated::set;

        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(FlywayAutoConfiguration.class))
                .withBean(DataSource.class, DriverManagerDataSource::new)
                .withBean(FlywayMigrationStrategy.class, () -> strategy)
                .run(context -> {
                    assertThat(context).hasSingleBean(Flyway.class);
                    Flyway flyway = context.getBean(Flyway.class);
                    assertThat(flyway.getConfiguration().getLocations())
                            .extracting(location -> location.getDescriptor())
                            .contains("classpath:db/migration");
                    assertThat(migrated).hasValue(flyway);
                });
    }
}

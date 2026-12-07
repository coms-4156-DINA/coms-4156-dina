package com.dina.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.JdbcTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Configures PostgreSQL DataSource, Flyway migrations, and JdbcTemplate
 * whenever {@code spring.datasource.url} is provided and non-blank.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnExpression("!'${spring.datasource.url:}'.trim().isEmpty()")
public final class PostgresPersistenceConfig {

    // -------------------------------------------------------------------------
    // [AI-Assisted: Claude 5 Sonnet] PostgreSQL + Flyway config wiring
    // -------------------------------------------------------------------------

    /**
     * Builds the pooled PostgreSQL DataSource and executes Flyway migrations.
     *
     * @param env Spring environment carrying datasource settings
     * @return initialized Hikari DataSource
     */
    @Bean(destroyMethod = "close")
    public DataSource dataSource(final Environment env) {
        final HikariConfig config = new HikariConfig();
        config.setJdbcUrl(env.getRequiredProperty("spring.datasource.url"));
        config.setUsername(
                env.getProperty("spring.datasource.username", "dina"));
        config.setPassword(
                env.getProperty("spring.datasource.password", "dina"));
        config.setMaximumPoolSize(Integer.parseInt(
                env.getProperty("dina.datasource.max-pool-size", "10")));
        final HikariDataSource dataSource = new HikariDataSource(config);
        Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .load()
                .migrate();
        return dataSource;
    }

    /**
     * Creates a JdbcTemplate bound to the PostgreSQL DataSource.
     *
     * @param dataSource active PostgreSQL DataSource
     * @return JdbcTemplate instance
     */
    @Bean
    public JdbcTemplate jdbcTemplate(final DataSource dataSource) {
        return new JdbcTemplate(dataSource);
    }

    /**
     * Creates the transaction manager for repository operations.
     *
     * @param dataSource active PostgreSQL DataSource
     * @return JDBC transaction manager
     */
    @Bean
    public PlatformTransactionManager transactionManager(
            final DataSource dataSource
    ) {
        return new JdbcTransactionManager(dataSource);
    }

    /**
     * Creates a TransactionTemplate for programmatic JDBC transactions.
     *
     * @param transactionManager JDBC transaction manager
     * @return transaction template
     */
    @Bean
    public TransactionTemplate transactionTemplate(
            final PlatformTransactionManager transactionManager
    ) {
        return new TransactionTemplate(transactionManager);
    }
}

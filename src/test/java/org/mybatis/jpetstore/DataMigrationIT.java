/*
 *    Copyright 2010-2026 the original author or authors.
 *
 *    Licensed under the Apache License, Version 2.0 (the "License");
 *    you may not use this file except in compliance with the License.
 *    You may obtain a copy of the License at
 *
 *       https://www.apache.org/licenses/LICENSE-2.0
 *
 *    Unless required by applicable law or agreed to in writing, software
 *    distributed under the License is distributed on an "AS IS" BASIS,
 *    WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *    See the License for the specific language governing permissions and
 *    limitations under the License.
 */
package org.mybatis.jpetstore;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Boots the app against a real PostgreSQL via Testcontainers; verifies Flyway V1/V2 migrations apply cleanly and seed
 * data is reachable. The test overrides the default test profile (HSQLDB) by activating only the "pg-it" profile.
 */
@Disabled("Two blockers (see docs/test-deferred.md): (1) Docker daemon required for Testcontainers; (2) Boot 3.4 + Testcontainers 1.20 + Mockito self-attach annotation-merge race fails ~40ms after JVM start, before Docker is contacted. Re-enable after Mockito agent attachment fix or Boot 3.4.1+ upgrade.")
@SpringBootTest(classes = JPetStoreApplication.class)
@ActiveProfiles("pg-it")
@Testcontainers
class DataMigrationIT {

  @Container
  static PostgreSQLContainer<?> pg = new PostgreSQLContainer<>("postgres:16-alpine");

  @DynamicPropertySource
  static void registerPgProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", pg::getJdbcUrl);
    registry.add("spring.datasource.username", pg::getUsername);
    registry.add("spring.datasource.password", pg::getPassword);
    registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
    registry.add("spring.flyway.enabled", () -> "true");
    registry.add("spring.sql.init.mode", () -> "never");
  }

  @Autowired
  private JdbcTemplate jdbcTemplate;

  @Test
  void flywayMigrationsApplyAndSeedDataIsPresent() {
    // Flyway should have run V1 + V2 — verify schema_history records both migrations
    Integer migrationCount = jdbcTemplate
        .queryForObject("SELECT COUNT(*) FROM flyway_schema_history WHERE success = true", Integer.class);
    assertThat(migrationCount).as("Flyway should have applied 2 migrations").isGreaterThanOrEqualTo(2);

    // Seed data: 5 categories
    Integer categoryCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM category", Integer.class);
    assertThat(categoryCount).as("category seed").isEqualTo(5);

    // Seed data: j2ee user exists in signon
    Integer j2eeUser = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM signon WHERE username = ?", Integer.class,
        "j2ee");
    assertThat(j2eeUser).as("j2ee seed account").isEqualTo(1);

    // Seed data: account record for j2ee
    String firstName = jdbcTemplate.queryForObject("SELECT firstname FROM account WHERE userid = ?", String.class,
        "j2ee");
    assertThat(firstName).as("j2ee account first name").isEqualTo("ABC");

    // Products exist
    Integer productCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM product", Integer.class);
    assertThat(productCount).as("product seed").isGreaterThan(0);
  }

}

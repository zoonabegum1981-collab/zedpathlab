package com.zedcom.zedpathlab;

import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
class ZedPathLabApplicationTests {
  @Autowired JdbcTemplate jdbc;

  @Test
  void applicationContextStartsAndAllMigrationsAreApplied() {
    Long successful = jdbc.queryForObject(
        "select count(*) from flyway_schema_history where success = true", Long.class);
    assertThat(successful).isGreaterThanOrEqualTo(9L);
  }

  @Test
  void coreClinicalAndSecurityTablesExist() {
    for (String table : new String[] {
        "lab_tenant", "app_user", "patient", "test_catalogue", "lab_order",
        "specimen", "test_result", "report_authorization", "license_record",
        "sms_outbox", "invoice", "invoice_item", "invoice_payment",
        "report_access_token", "audit_event"
    }) {
      Integer count = jdbc.queryForObject(
          "select count(*) from information_schema.tables where table_schema='public' and table_name=?",
          Integer.class, table);
      assertThat(count).as("table %s should exist", table).isEqualTo(1);
    }
  }
}

package com.zedcom.zedpathlab;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.UUID;
import org.springframework.dao.DataAccessException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
class DatabaseMigrationSmokeTest {
  @Autowired JdbcTemplate jdbc;

  @Test
  void auditEventRowsRejectActualUpdatesAndDeletes() {
    UUID tenantId = UUID.randomUUID();
    UUID eventId = UUID.randomUUID();
    jdbc.update(
        "insert into lab_tenant(id,legal_name,display_name) values(?,?,?)",
        tenantId, "Audit immutability test", "Audit immutability test");
    jdbc.update(
        "insert into audit_event(id,tenant_id,action,entity_type,entity_id,details) values(?,?,?,?,?,?::jsonb)",
        eventId, tenantId, "TEST_AUDIT_IMMUTABILITY", "TEST", eventId, "{\"source\":\"integration-test\"}");

    assertThatThrownBy(() -> jdbc.update(
        "update audit_event set action=? where id=?", "TAMPERED", eventId))
        .isInstanceOf(DataAccessException.class)
        .hasStackTraceContaining("audit_event rows are append-only");

    assertThatThrownBy(() -> jdbc.update(
        "delete from audit_event where id=?", eventId))
        .isInstanceOf(DataAccessException.class)
        .hasStackTraceContaining("audit_event rows are append-only");

    assertThat(jdbc.queryForObject(
        "select action from audit_event where id=?", String.class, eventId))
        .isEqualTo("TEST_AUDIT_IMMUTABILITY");
    assertThat(jdbc.queryForObject(
        "select count(*) from audit_event where id=?", Integer.class, eventId))
        .isEqualTo(1);
  }

  @Test
  void flywayCreatesCoreAndBillingTables() {
    Integer successful = jdbc.queryForObject(
        "select count(*) from flyway_schema_history where success = true", Integer.class);
    assertThat(successful).isGreaterThanOrEqualTo(13);

    List<String> tables = List.of(
        "lab_tenant", "app_user", "patient", "test_catalogue", "lab_order",
        "specimen", "test_result", "report_authorization", "license_record",
        "sms_outbox", "invoice", "invoice_item", "invoice_payment",\n        "user_mfa_credential", "mfa_auth_challenge", "user_mfa_recovery_code",\n        "account_recovery_token");
    Boolean tokenVersionExists = jdbc.queryForObject(
        "select exists (select 1 from information_schema.columns where table_schema='public' and table_name='app_user' and column_name='token_version')",
        Boolean.class);
    assertThat(tokenVersionExists).isTrue();

    Boolean lastTotpStepExists = jdbc.queryForObject(
        "select exists (select 1 from information_schema.columns where table_schema='public' and table_name='user_mfa_credential' and column_name='last_totp_step')",
        Boolean.class);
    assertThat(lastTotpStepExists).isTrue();
    Boolean emailVerifiedExists = jdbc.queryForObject(
        "select exists (select 1 from information_schema.columns where table_schema='public' and table_name='app_user' and column_name='email_verified')",
        Boolean.class);
    assertThat(emailVerifiedExists).isTrue();



    Integer immutableAuditTriggers = jdbc.queryForObject(
        "select count(*) from pg_trigger where tgrelid = 'audit_event'::regclass and not tgisinternal and tgname in ('audit_event_no_update', 'audit_event_no_delete')",
        Integer.class);
    assertThat(immutableAuditTriggers).isEqualTo(2);

    for (String table : tables) {
      Boolean exists = jdbc.queryForObject(
          "select to_regclass(?) is not null", Boolean.class, "public." + table);
      assertThat(exists).as("table %s should exist after Flyway migration", table).isTrue();
    }
  }
}

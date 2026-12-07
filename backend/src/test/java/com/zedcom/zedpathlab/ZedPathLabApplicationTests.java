package com.zedcom.zedpathlab;

import static org.assertj.core.api.Assertions.assertThat;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import com.zedcom.zedpathlab.reports.ReportAccessService;

@SpringBootTest
class ZedPathLabApplicationTests {
  @Autowired JdbcTemplate jdbc;
  @Autowired ReportAccessService reportAccess;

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

  @Test
  @Transactional
  void reportAccessLinkIsSingleUse() {
    UUID tenant=UUID.randomUUID(), patient=UUID.randomUUID(), order=UUID.randomUUID();
    jdbc.update("insert into lab_tenant(id,legal_name,display_name) values(?,?,?)",tenant,"Test Lab","Test Lab");
    jdbc.update("insert into patient(id,tenant_id,patient_number,full_name) values(?,?,?,?)",patient,tenant,"T-"+patient.toString().substring(0,8),"Test Patient");
    jdbc.update("insert into lab_order(id,tenant_id,patient_id,order_number) values(?,?,?,?)",order,tenant,patient,"ORD-"+order);
    String token=reportAccess.issue(tenant,patient,order);
    assertThat(reportAccess.consume(token)).isPresent();
    assertThat(reportAccess.consume(token)).isEmpty();
  }
}

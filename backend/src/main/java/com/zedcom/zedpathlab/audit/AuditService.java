package com.zedcom.zedpathlab.audit;

import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class AuditService {
  private final JdbcTemplate jdbc;

  public AuditService(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  public void record(UUID tenantId, UUID actorId, String action, String entityType, UUID entityId) {
    jdbc.update(
        "insert into audit_event(tenant_id,actor_user_id,action,entity_type,entity_id) values(?,?,?,?,?)",
        tenantId, actorId, action, entityType, entityId);
  }
}

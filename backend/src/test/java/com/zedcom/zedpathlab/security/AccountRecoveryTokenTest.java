package com.zedcom.zedpathlab.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.verify;

import com.zedcom.zedpathlab.security.AccountRecoveryController.Request;
import com.zedcom.zedpathlab.security.AccountRecoveryController.ResetRequest;
import com.zedcom.zedpathlab.security.AccountRecoveryController.VerifyRequest;
import java.util.Arrays;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.mockito.ArgumentCaptor;

@SpringBootTest(properties = {
    "zedpathlab.security.account-recovery.enabled=true",
    "spring.mail.host=smtp.example.test",
    "SMTP_FROM=no-reply@example.test",
    "management.health.mail.enabled=false"
})
class AccountRecoveryTokenTest {
  @Autowired JdbcTemplate jdbc;
  @Autowired AccountRecoveryController recovery;
  @Autowired PasswordEncoder passwords;
  @MockBean JavaMailSender mailSender;

  private UUID tenantId;
  private UUID userId;
  private String email;

  @BeforeEach
  void createIsolatedAccount() {
    doNothing().when(mailSender).send(any(SimpleMailMessage.class));
    tenantId = UUID.randomUUID();
    userId = UUID.randomUUID();
    email = "recovery-" + userId + "@example.test";
    jdbc.update("insert into lab_tenant(id,legal_name,display_name) values(?,?,?)",
        tenantId, "Recovery integration test", "Recovery integration test");
    jdbc.update("""
        insert into app_user(id,tenant_id,email,password_hash,full_name,active,mfa_required,email_verified)
        values(?,?,?,?,?,true,false,false)
        """, userId, tenantId, email, passwords.encode("old-test-password"), "Recovery Test User");
  }

  @Test
  void verifiesEmailWithExpiringSingleUseToken() {
    ResponseEntity<?> requested = recovery.requestVerification(new Request(tenantId, email));
    assertThat(requested.getStatusCode().value()).isEqualTo(202);
    String token = deliveredToken();

    ResponseEntity<?> confirmed = recovery.confirmVerification(new VerifyRequest(token));
    assertThat(confirmed.getStatusCode().value()).isEqualTo(204);
    assertThat(jdbc.queryForObject(
        "select email_verified from app_user where id=? and tenant_id=?", Boolean.class, userId, tenantId))
        .isTrue();

    ResponseEntity<?> replay = recovery.confirmVerification(new VerifyRequest(token));
    assertThat(replay.getStatusCode().value()).isEqualTo(400);
  }

  @Test
  void passwordResetConsumesTokenAndRevokesExistingSessions() {
    jdbc.update("update app_user set email_verified=true where id=? and tenant_id=?", userId, tenantId);
    ResponseEntity<?> requested = recovery.requestPasswordReset(new Request(tenantId, email));
    assertThat(requested.getStatusCode().value()).isEqualTo(202);
    String token = deliveredToken();

    ResponseEntity<?> reset = recovery.resetPassword(new ResetRequest(token, "new-strong-password-123"));
    assertThat(reset.getStatusCode().value()).isEqualTo(204);
    assertThat(jdbc.queryForObject("select token_version from app_user where id=? and tenant_id=?",
        Integer.class, userId, tenantId)).isEqualTo(1);
    String storedHash = jdbc.queryForObject("select password_hash from app_user where id=? and tenant_id=?",
        String.class, userId, tenantId);
    assertThat(passwords.matches("new-strong-password-123", storedHash)).isTrue();

    ResponseEntity<?> replay = recovery.resetPassword(new ResetRequest(token, "another-strong-password-456"));
    assertThat(replay.getStatusCode().value()).isEqualTo(400);
    verify(mailSender).send(any(SimpleMailMessage.class));
  }

  private String deliveredToken() {
    ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
    verify(mailSender).send(captor.capture());
    String[] lines = captor.getValue().getText().split("\\R");
    int marker = Arrays.asList(lines).indexOf("Your one-time security token:");
    assertThat(marker).isGreaterThanOrEqualTo(0);
    return lines[marker + 1];
  }
}

package com.zedcom.zedpathlab.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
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
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.mockito.ArgumentCaptor;

@SpringBootTest(properties = {
    "zedpathlab.security.account-recovery.enabled=true",
    "spring.mail.host=smtp.example.test",
    "spring.mail.username=test-user",
    "spring.mail.password=test-password",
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

  @Test
  void expiredVerificationTokenCannotBeUsed() {
    recovery.requestVerification(new Request(tenantId, email));
    String token = deliveredToken();
    jdbc.update("update account_recovery_token set expires_at=now()-interval '1 second' where token_hash=?",
        tokenHash(token));
    ResponseEntity<?> expired = recovery.confirmVerification(new VerifyRequest(token));
    assertThat(expired.getStatusCode().value()).isEqualTo(400);
    assertThat(jdbc.queryForObject(
        "select email_verified from app_user where id=? and tenant_id=?", Boolean.class, userId, tenantId))
        .isFalse();
  }

  @Test
  void requestThrottleIsPerAccountAndPurpose() {
    ResponseEntity<?> first = recovery.requestVerification(new Request(tenantId, email));
    ResponseEntity<?> second = recovery.requestVerification(new Request(tenantId, email));
    assertThat(first.getStatusCode().value()).isEqualTo(202);
    assertThat(second.getStatusCode().value()).isEqualTo(202);
    verify(mailSender, org.mockito.Mockito.times(1)).send(any(SimpleMailMessage.class));
    assertThat(jdbc.queryForObject(
        "select count(*) from account_recovery_token where tenant_id=? and user_id=? and purpose='VERIFY_EMAIL'",
        Integer.class, tenantId, userId)).isEqualTo(1);
  }

  @Test
  void anotherTenantCannotRequestTokenForThisTenantAccount() {
    UUID otherTenant = UUID.randomUUID();
    jdbc.update("insert into lab_tenant(id,legal_name,display_name) values(?,?,?)",
        otherTenant, "Other tenant", "Other tenant");
    ResponseEntity<?> response = recovery.requestVerification(new Request(otherTenant, email));
    assertThat(response.getStatusCode().value()).isEqualTo(202);
    assertThat(jdbc.queryForObject(
        "select count(*) from account_recovery_token where tenant_id=? and purpose='VERIFY_EMAIL'",
        Integer.class, otherTenant)).isZero();
    org.mockito.Mockito.verifyNoInteractions(mailSender);
  }


  @Test
  void passwordLongerThanBcryptByteLimitDoesNotConsumeResetToken() {
    jdbc.update("update app_user set email_verified=true where id=? and tenant_id=?", userId, tenantId);
    recovery.requestPasswordReset(new Request(tenantId, email));
    String token = deliveredToken();

    String tooLongInUtf8 = "é".repeat(37); // 74 UTF-8 bytes, but within the character-count limit.
    ResponseEntity<?> rejected = recovery.resetPassword(new ResetRequest(token, tooLongInUtf8));
    assertThat(rejected.getStatusCode().value()).isEqualTo(400);
    assertThat(jdbc.queryForObject(
        "select count(*) from account_recovery_token where token_hash=? and consumed_at is null",
        Integer.class, tokenHash(token))).isEqualTo(1);

    ResponseEntity<?> accepted = recovery.resetPassword(new ResetRequest(token, "valid-new-password-123"));
    assertThat(accepted.getStatusCode().value()).isEqualTo(204);
  }

  @Test
  void mailFailureKeepsGenericResponseAndRollsBackUnusableToken() {
    doThrow(new MailSendException("simulated SMTP outage"))
        .when(mailSender).send(any(SimpleMailMessage.class));

    ResponseEntity<?> response = recovery.requestVerification(new Request(tenantId, email));

    assertThat(response.getStatusCode().value()).isEqualTo(202);
    assertThat(response.getBody().toString())
        .contains("If the account is eligible")
        .doesNotContain(email);
    assertThat(jdbc.queryForObject(
        "select count(*) from account_recovery_token where tenant_id=? and user_id=? and purpose='VERIFY_EMAIL'",
        Integer.class, tenantId, userId)).isZero();
  }

  @Test
  void recoveryTokenCannotBeUsedForAnotherPurpose() {
    recovery.requestVerification(new Request(tenantId, email));
    String verificationToken = deliveredToken();

    ResponseEntity<?> wrongPurpose = recovery.resetPassword(
        new ResetRequest(verificationToken, "valid-new-password-123"));
    assertThat(wrongPurpose.getStatusCode().value()).isEqualTo(400);
    assertThat(jdbc.queryForObject(
        "select count(*) from account_recovery_token where token_hash=? and consumed_at is null",
        Integer.class, tokenHash(verificationToken))).isEqualTo(1);

    ResponseEntity<?> correctPurpose = recovery.confirmVerification(new VerifyRequest(verificationToken));
    assertThat(correctPurpose.getStatusCode().value()).isEqualTo(204);
  }

  private static String tokenHash(String token) {
    try {
      return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
          .digest(token.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    } catch (java.security.NoSuchAlgorithmException impossible) {
      throw new IllegalStateException("SHA-256 is unavailable", impossible);
    }
  }

  private String deliveredToken() {
    ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
    verify(mailSender).send(captor.capture());
    String[] lines = captor.getValue().getText().split("\\R");
    int marker = Arrays.asList(lines).indexOf("Your one-time security token is:");
    assertThat(marker).isGreaterThanOrEqualTo(0);
    return lines[marker + 1];
  }
}

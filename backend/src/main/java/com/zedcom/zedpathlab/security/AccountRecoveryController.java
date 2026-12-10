package com.zedcom.zedpathlab.security;

import com.zedcom.zedpathlab.audit.AuditService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.MailException;
import org.springframework.transaction.interceptor.TransactionAspectSupport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth/recovery")
public class AccountRecoveryController {
  private static final Logger log = LoggerFactory.getLogger(AccountRecoveryController.class);
  private static final long VERIFY_TTL_SECONDS = 1800;
  private static final long RESET_TTL_SECONDS = 900;
  private static final SecureRandom RANDOM = new SecureRandom();

  private final JdbcTemplate jdbc;
  private final PasswordEncoder passwords;
  private final AuditService audit;
  private final ObjectProvider<JavaMailSender> mailSenders;
  private final String mailHost;
  private final String mailFrom;
  private final String mailUsername;
  private final String mailPassword;
  private final boolean smtpAuth;
  private final boolean starttlsEnabled;
  private final boolean starttlsRequired;
  private final boolean enabled;

  public AccountRecoveryController(JdbcTemplate jdbc, PasswordEncoder passwords, AuditService audit,
      ObjectProvider<JavaMailSender> mailSenders,
      @Value("${spring.mail.host:}") String mailHost,
      @Value("${SMTP_FROM:${spring.mail.username:}}") String mailFrom,
      @Value("${spring.mail.username:}") String mailUsername,
      @Value("${spring.mail.password:}") String mailPassword,
      @Value("${spring.mail.properties.mail.smtp.auth:true}") boolean smtpAuth,
      @Value("${spring.mail.properties.mail.smtp.starttls.enable:true}") boolean starttlsEnabled,
      @Value("${spring.mail.properties.mail.smtp.starttls.required:true}") boolean starttlsRequired,
      @Value("${zedpathlab.security.account-recovery.enabled:false}") boolean enabled) {
    this.jdbc = jdbc;
    this.passwords = passwords;
    this.audit = audit;
    this.mailSenders = mailSenders;
    this.mailHost = mailHost;
    this.mailFrom = mailFrom;
    this.mailUsername = mailUsername;
    this.mailPassword = mailPassword;
    this.smtpAuth = smtpAuth;
    this.starttlsEnabled = starttlsEnabled;
    this.starttlsRequired = starttlsRequired;
    this.enabled = enabled;
  }

  public record Request(@NotNull UUID tenantId, @Email @NotBlank String email) {}
  public record VerifyRequest(@NotBlank String token) {}
  public record ResetRequest(@NotBlank String token, @NotBlank @Size(min=12,max=128) String newPassword) {}
  private record TokenOwner(UUID userId, UUID tenantId, String purpose) {}

  @Transactional
  @PostMapping("/verification/request")
  public ResponseEntity<?> requestVerification(@Valid @RequestBody Request request) {
    if (!enabled) return disabled();
    try { ensureDeliveryConfigured(); } catch (IllegalStateException ex) { return deliveryUnavailable(); }
    try { issueIfEligible(request, "VERIFY_EMAIL"); }
    catch (MailException ex) { log.warn("Account verification email delivery failed"); TransactionAspectSupport.currentTransactionStatus().setRollbackOnly(); }
    return accepted();
  }

  @PostMapping("/verification/confirm")
  @Transactional
  public ResponseEntity<?> confirmVerification(@Valid @RequestBody VerifyRequest request) {
    if (!enabled) return disabled();
    TokenOwner owner = lockToken(request.token(), "VERIFY_EMAIL");
    if (owner == null) return invalidToken();
    int changed = jdbc.update(
        "update app_user set email_verified=true where id=? and tenant_id=? and active=true",
        owner.userId(), owner.tenantId());
    if (changed != 1) return invalidToken();
    consume(request.token(), owner);
    audit.record(owner.tenantId(), owner.userId(), "AUTH_EMAIL_VERIFIED", "APP_USER", owner.userId());
    return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
  }

  @Transactional
  @PostMapping("/password/request")
  public ResponseEntity<?> requestPasswordReset(@Valid @RequestBody Request request) {
    if (!enabled) return disabled();
    try { ensureDeliveryConfigured(); } catch (IllegalStateException ex) { return deliveryUnavailable(); }
    try { issueIfEligible(request, "PASSWORD_RESET"); }
    catch (MailException ex) { log.warn("Password reset email delivery failed"); TransactionAspectSupport.currentTransactionStatus().setRollbackOnly(); }
    return accepted();
  }

  @PostMapping("/password/reset")
  @Transactional
  public ResponseEntity<?> resetPassword(@Valid @RequestBody ResetRequest request) {
    if (!enabled) return disabled();
    if (request.newPassword().getBytes(StandardCharsets.UTF_8).length > 72) return invalidPassword();
    TokenOwner owner = lockToken(request.token(), "PASSWORD_RESET");
    if (owner == null) return invalidToken();
    Integer verified = jdbc.queryForObject(
        "select count(*) from app_user where id=? and tenant_id=? and active=true and email_verified=true",
        Integer.class, owner.userId(), owner.tenantId());
    if (verified == null || verified != 1) return invalidToken();

    int changed = jdbc.update(
        "update app_user set password_hash=?, token_version=token_version+1 where id=? and tenant_id=? and active=true and email_verified=true",
        passwords.encode(request.newPassword()), owner.userId(), owner.tenantId());
    if (changed != 1) return invalidToken();
    consume(request.token(), owner);
    jdbc.update(
        "update account_recovery_token set consumed_at=now() where tenant_id=? and user_id=? and purpose='PASSWORD_RESET' and consumed_at is null",
        owner.tenantId(), owner.userId());
    audit.record(owner.tenantId(), owner.userId(), "AUTH_PASSWORD_RESET", "APP_USER", owner.userId());
    return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
  }

  private void issueIfEligible(Request request, String purpose) {
    List<Map<String,Object>> users = jdbc.queryForList(
        "select id,email,email_verified,active from app_user where tenant_id=? and lower(email)=lower(?) for update",
        request.tenantId(), request.email().trim());
    // Fail closed if legacy data contains multiple case-insensitive matches.
    // Never issue a recovery token against an ambiguous tenant/email identity.
    if (users.size() != 1) return;
    Map<String,Object> user = users.get(0);
    if (!Boolean.TRUE.equals(user.get("active"))) return;
    boolean verified = Boolean.TRUE.equals(user.get("email_verified"));
    if ((purpose.equals("PASSWORD_RESET") && !verified) || (purpose.equals("VERIFY_EMAIL") && verified)) return;
    UUID userId = (UUID) user.get("id");

    Integer recentlyIssued = jdbc.queryForObject(
        "select count(*) from account_recovery_token where tenant_id=? and user_id=? and purpose=? and created_at>now()-interval '60 seconds'",
        Integer.class, request.tenantId(), userId, purpose);
    if (recentlyIssued != null && recentlyIssued > 0) return;

    byte[] bytes = new byte[32];
    RANDOM.nextBytes(bytes);
    String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    long ttl = purpose.equals("VERIFY_EMAIL") ? VERIFY_TTL_SECONDS : RESET_TTL_SECONDS;
    jdbc.update("update account_recovery_token set consumed_at=now() where tenant_id=? and user_id=? and purpose=? and consumed_at is null", request.tenantId(), userId, purpose);
    jdbc.update(
        "insert into account_recovery_token(token_hash,tenant_id,user_id,purpose,expires_at) values(?,?,?,?,?)",
        sha256(raw), request.tenantId(), userId, purpose, Timestamp.from(Instant.now().plusSeconds(ttl)));

    SimpleMailMessage message = new SimpleMailMessage();
    message.setFrom(mailFrom);
    message.setTo((String) user.get("email"));
    message.setSubject(purpose.equals("VERIFY_EMAIL") ? "Verify your ZedPathLab email" : "Reset your ZedPathLab password");
    message.setText("A request was made for your ZedPathLab account.\n\n"
        + "Your one-time security token is:\n" + raw + "\n\n"
        + "It expires in " + (ttl / 60) + " minutes and can be used only once. "
        + "If you did not request this, ignore this message. Do not share this token.");
    mailSenders.getObject().send(message);
    audit.record(request.tenantId(), userId,
        purpose.equals("VERIFY_EMAIL") ? "AUTH_EMAIL_VERIFICATION_ISSUED" : "AUTH_PASSWORD_RESET_REQUESTED",
        "APP_USER", userId);
  }

  private TokenOwner lockToken(String raw, String purpose) {
    if (raw == null || raw.isBlank()) return null;
    String hash = sha256(raw);
    List<TokenOwner> candidates = jdbc.query(
        "select user_id,tenant_id,purpose from account_recovery_token where token_hash=? and purpose=? and consumed_at is null and expires_at>now()",
        (rs,n) -> new TokenOwner(rs.getObject(1, UUID.class), rs.getObject(2, UUID.class), rs.getString(3)),
        hash, purpose);
    if (candidates.isEmpty()) return null;
    TokenOwner candidate = candidates.get(0);
    List<UUID> activeUsers = jdbc.query(
        "select id from app_user where id=? and tenant_id=? and active=true for update",
        (rs,n) -> rs.getObject(1, UUID.class), candidate.userId(), candidate.tenantId());
    if (activeUsers.isEmpty()) return null;
    List<TokenOwner> locked = jdbc.query(
        "select user_id,tenant_id,purpose from account_recovery_token where token_hash=? and purpose=? and consumed_at is null and expires_at>now() for update",
        (rs,n) -> new TokenOwner(rs.getObject(1, UUID.class), rs.getObject(2, UUID.class), rs.getString(3)),
        hash, purpose);
    return locked.isEmpty() ? null : locked.get(0);
  }

  private void consume(String raw, TokenOwner owner) {
    int changed = jdbc.update(
        "update account_recovery_token set consumed_at=now() where token_hash=? and tenant_id=? and user_id=? and purpose=? and consumed_at is null",
        sha256(raw), owner.tenantId(), owner.userId(), owner.purpose());
    if (changed != 1) throw new IllegalStateException("Recovery token could not be consumed");
  }

  private void ensureDeliveryConfigured() {
    if (mailHost.isBlank() || mailFrom.isBlank() || mailSenders.getIfAvailable() == null
        || !starttlsEnabled || !starttlsRequired
        || (smtpAuth && (mailUsername.isBlank() || mailPassword.isBlank())))
      throw new IllegalStateException("Account recovery email delivery is not securely configured");
  }

  private ResponseEntity<?> accepted() {
    return ResponseEntity.accepted().cacheControl(CacheControl.noStore())
        .body(Map.of("message", "If the account is eligible, instructions will be sent to its registered email address."));
  }

  private ResponseEntity<?> disabled() {
    return ResponseEntity.notFound().cacheControl(CacheControl.noStore()).build();
  }

  private ResponseEntity<?> deliveryUnavailable() {
    return ResponseEntity.status(503).cacheControl(CacheControl.noStore())
        .body(Map.of("error", "Account recovery delivery is temporarily unavailable."));
  }

  private ResponseEntity<?> invalidPassword() {
    return ResponseEntity.badRequest().cacheControl(CacheControl.noStore())
        .body(Map.of("error", "Choose a password of 12 or more characters and no more than 72 UTF-8 bytes."));
  }

  private ResponseEntity<?> invalidToken() {
    return ResponseEntity.badRequest().cacheControl(CacheControl.noStore())
        .body(Map.of("error", "The security token is invalid, expired, or already used."));
  }

  private static String sha256(String value) {
    try {
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
          .digest(value.getBytes(StandardCharsets.UTF_8)));
    } catch (Exception ex) {
      throw new IllegalStateException("SHA-256 unavailable", ex);
    }
  }
}

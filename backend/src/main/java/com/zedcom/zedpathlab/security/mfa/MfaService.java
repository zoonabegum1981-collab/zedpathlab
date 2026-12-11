package com.zedcom.zedpathlab.security.mfa;

import com.zedcom.zedpathlab.audit.AuditService;
import com.zedcom.zedpathlab.security.AppUser;
import com.zedcom.zedpathlab.security.AppUserRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MfaService {
  private final JdbcTemplate jdbc;
  private final TotpService totp;
  private final ObjectProvider<MfaSecretCipher> cipherProvider;
  private final AppUserRepository users;
  private final AuditService audit;
  private final SecureRandom random = new SecureRandom();

  public record Enrollment(String secret, String provisioningUri) {}
  public record Challenge(UUID challengeId, UUID userId, UUID tenantId, String purpose) {}
  public record Verification(boolean accepted, boolean recoveryCodeUsed, UUID userId, UUID tenantId) {}

  public MfaService(JdbcTemplate jdbc, TotpService totp, ObjectProvider<MfaSecretCipher> cipherProvider,
      AppUserRepository users, AuditService audit) {
    this.jdbc=jdbc; this.totp=totp; this.cipherProvider=cipherProvider;
    this.users=users; this.audit=audit;
  }

  private MfaSecretCipher cipher() {
    MfaSecretCipher value=cipherProvider.getIfAvailable();
    if(value==null) throw new IllegalStateException("MFA is disabled or its encryption key is not configured");
    return value;
  }

  public boolean isEnabled(UUID userId, UUID tenantId) {
    Integer count=jdbc.queryForObject(
      "select count(*) from user_mfa_credential where user_id=? and tenant_id=? and enabled_at is not null and secret_ciphertext is not null",
      Integer.class,userId,tenantId);
    return count!=null && count>0;
  }

  @Transactional
  public String createChallenge(AppUser user, String purpose) {
    if(!List.of("LOGIN","SETUP").contains(purpose)) throw new IllegalArgumentException("Invalid MFA challenge purpose");
    byte[] bytes=new byte[32]; random.nextBytes(bytes);
    String raw=Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    jdbc.update("insert into mfa_auth_challenge(token_hash,user_id,tenant_id,purpose,expires_at) values(?,?,?,?,?)",
      sha256(raw),user.getId(),user.getTenantId(),purpose,Timestamp.from(Instant.now().plusSeconds(300)));
    audit.record(user.getTenantId(),user.getId(),purpose.equals("SETUP")?"AUTH_MFA_SETUP_CHALLENGE_ISSUED":"AUTH_MFA_LOGIN_CHALLENGE_ISSUED","APP_USER",user.getId());
    return raw;
  }

  @Transactional
  public Enrollment beginEnrollment(UUID userId, UUID tenantId) {
    AppUser user=users.findByTenantIdAndEmailIgnoreCase(tenantId,
        jdbc.queryForObject("select email from app_user where id=? and tenant_id=?",String.class,userId,tenantId))
        .orElseThrow(() -> new IllegalArgumentException("User not found"));
    String secret=totp.newSecret();
    String encrypted=cipher().encrypt(secret);
    jdbc.update("""
      insert into user_mfa_credential(user_id,tenant_id,pending_secret_ciphertext,updated_at)
      values(?,?,?,now())
      on conflict(user_id) do update set tenant_id=excluded.tenant_id,
        pending_secret_ciphertext=excluded.pending_secret_ciphertext,updated_at=now()
      """,userId,tenantId,encrypted);
    audit.record(tenantId,userId,"AUTH_MFA_ENROLLMENT_STARTED","APP_USER",userId);
    return new Enrollment(secret,totp.provisioningUri(user.getEmail(),"ZedPathLab",secret));
  }

  @Transactional
  public List<String> confirmEnrollment(UUID userId, UUID tenantId, String code) {
    if(isUserLocked(userId,tenantId)) throw new IllegalArgumentException("MFA verification is temporarily locked");
    String encrypted=jdbc.query("select pending_secret_ciphertext from user_mfa_credential where user_id=? and tenant_id=? for update",
      rs -> rs.next()?rs.getString(1):null,userId,tenantId);
    long acceptedStep=encrypted==null?-1:totp.matchingStep(cipher().decrypt(encrypted),code,Instant.now());
    if(acceptedStep<0) {
      throw new IllegalArgumentException("Authenticator code is invalid or enrollment has expired");
    }
    jdbc.update("update user_mfa_credential set secret_ciphertext=pending_secret_ciphertext,pending_secret_ciphertext=null,enabled_at=now(),last_totp_step=?,failed_attempts=0,locked_until=null,updated_at=now() where user_id=? and tenant_id=?",
      acceptedStep,userId,tenantId);
    jdbc.update("update app_user set mfa_required=true where id=? and tenant_id=?",userId,tenantId);
    jdbc.update("delete from user_mfa_recovery_code where user_id=? and tenant_id=?",userId,tenantId);
    List<String> codes=new ArrayList<>();
    for(int i=0;i<10;i++) {
      byte[] bytes=new byte[12]; random.nextBytes(bytes);
      String raw=Base64.getUrlEncoder().withoutPadding().encodeToString(bytes).toUpperCase(Locale.ROOT);
      String display=raw.substring(0,6)+"-"+raw.substring(6,12)+"-"+raw.substring(12);
      codes.add(display);
      jdbc.update("insert into user_mfa_recovery_code(user_id,tenant_id,code_hash) values(?,?,?)",
        userId,tenantId,hashRecovery(normalizeRecovery(display)));
    }
    audit.record(tenantId,userId,"AUTH_MFA_ENABLED","APP_USER",userId);
    return codes;
  }

  @Transactional
  public Verification verifyLoginChallenge(String rawToken, String code) {
    Challenge challenge=lockChallenge(rawToken,"LOGIN");
    if(challenge==null) return new Verification(false,false,null,null);
    if(isLocked(challenge)) return new Verification(false,false,null,null);
    boolean recovery=verifyCode(challenge,code);
    if(!recovery) {
      long step=matchingTotpStep(challenge,code);
      if(step<0 || jdbc.update("update user_mfa_credential set last_totp_step=?,updated_at=now() where user_id=? and tenant_id=? and (last_totp_step is null or last_totp_step < ?)",
          step,challenge.userId(),challenge.tenantId(),step)!=1) {
        recordFailure(challenge);
        audit.record(challenge.tenantId(),challenge.userId(),"AUTH_MFA_CHALLENGE_FAILED","APP_USER",challenge.userId());
        return new Verification(false,false,null,null);
      }
    }
    consumeChallenge(rawToken);
    resetFailures(challenge);
    audit.record(challenge.tenantId(),challenge.userId(),recovery?"AUTH_MFA_RECOVERY_CODE_USED":"AUTH_MFA_CHALLENGE_SUCCEEDED","APP_USER",challenge.userId());
    return new Verification(true,recovery,challenge.userId(),challenge.tenantId());
  }

  @Transactional
  public void recordEnrollmentFailure(UUID userId,UUID tenantId) {
    jdbc.update("""
      update user_mfa_credential set failed_attempts=failed_attempts+1,
        locked_until=case when failed_attempts+1>=5 then now()+interval '15 minutes' else locked_until end,
        updated_at=now()
      where user_id=? and tenant_id=? and (locked_until is null or locked_until<=now())
      """,userId,tenantId);
    audit.record(tenantId,userId,"AUTH_MFA_ENROLLMENT_FAILED","APP_USER",userId);
  }

  private boolean isUserLocked(UUID userId,UUID tenantId) {
    List<Instant> rows=jdbc.query("select locked_until from user_mfa_credential where user_id=? and tenant_id=?",
      (rs,n)->rs.getTimestamp(1)==null?null:rs.getTimestamp(1).toInstant(),userId,tenantId);
    return !rows.isEmpty() && rows.get(0)!=null && rows.get(0).isAfter(Instant.now());
  }

  @Transactional
  public Challenge validateSetupChallenge(String rawToken) {
    Challenge challenge=lockChallenge(rawToken,"SETUP");
    if(challenge==null || isLocked(challenge)) throw new IllegalArgumentException("Setup session is invalid or expired");
    return challenge;
  }

  @Transactional
  public void recordSetupFailure(String rawToken) {
    Challenge challenge=lockChallenge(rawToken,"SETUP");
    if(challenge!=null && !isLocked(challenge)) {
      recordFailure(challenge);
      audit.record(challenge.tenantId(),challenge.userId(),"AUTH_MFA_ENROLLMENT_FAILED","APP_USER",challenge.userId());
    }
  }

  @Transactional
  public void consumeSetupChallenge(String rawToken) { consumeChallenge(rawToken); }

  private Challenge lockChallenge(String raw,String purpose) {
    if(raw==null || raw.isBlank()) return null;
    List<Challenge> rows=jdbc.query("""
      select id,user_id,tenant_id,purpose from mfa_auth_challenge
      where token_hash=? and purpose=? and consumed_at is null and expires_at>now() and attempts<5
      for update
      """,(rs,n)->new Challenge(rs.getObject(1,UUID.class),rs.getObject(2,UUID.class),rs.getObject(3,UUID.class),rs.getString(4)),sha256(raw),purpose);
    return rows.isEmpty()?null:rows.get(0);
  }

  private boolean isLocked(Challenge c) {
    List<Instant> rows=jdbc.query("select locked_until from user_mfa_credential where user_id=? and tenant_id=?",
      (rs,n)->rs.getTimestamp(1)==null?null:rs.getTimestamp(1).toInstant(),c.userId(),c.tenantId());
    return !rows.isEmpty() && rows.get(0)!=null && rows.get(0).isAfter(Instant.now());
  }

  private long matchingTotpStep(Challenge c,String code) {
    String encrypted=jdbc.query("select secret_ciphertext from user_mfa_credential where user_id=? and tenant_id=? and enabled_at is not null",
      rs->rs.next()?rs.getString(1):null,c.userId(),c.tenantId());
    return encrypted==null?-1:totp.matchingStep(cipher().decrypt(encrypted),code,Instant.now());
  }

  private boolean verifyCode(Challenge c,String code) {
    if(code==null || code.isBlank()) return false;
    List<Map.Entry<UUID,String>> rows=jdbc.query(
      "select id,code_hash from user_mfa_recovery_code where user_id=? and tenant_id=? and used_at is null",
      (rs,n)->Map.entry(rs.getObject(1,UUID.class),rs.getString(2)),c.userId(),c.tenantId());
    for(var row:rows) {
      if(matchesRecovery(normalizeRecovery(code),row.getValue())) {
        return jdbc.update("update user_mfa_recovery_code set used_at=now() where id=? and used_at is null",row.getKey())==1;
      }
    }
    return false;
  }

  private void recordFailure(Challenge c) {
    jdbc.update("update mfa_auth_challenge set attempts=attempts+1 where id=? and consumed_at is null and attempts<5",c.challengeId());
    jdbc.update("""
      insert into user_mfa_credential(user_id,tenant_id,failed_attempts,locked_until)
      values(?,?,1,null)
      on conflict(user_id) do update set failed_attempts=user_mfa_credential.failed_attempts+1,
      locked_until=case when user_mfa_credential.failed_attempts+1>=5 then now()+interval '15 minutes' else user_mfa_credential.locked_until end,
      updated_at=now()
      """,c.userId(),c.tenantId());
  }

  private void resetFailures(Challenge c) {
    jdbc.update("update user_mfa_credential set failed_attempts=0,locked_until=null where user_id=? and tenant_id=?",c.userId(),c.tenantId());
  }

  private void consumeChallenge(String raw) {
    jdbc.update("update mfa_auth_challenge set consumed_at=now() where token_hash=? and consumed_at is null",sha256(raw));
  }

  private String hashRecovery(String normalizedCode) {
    byte[] salt=new byte[16]; random.nextBytes(salt);
    String saltHex=HexFormat.of().formatHex(salt);
    return saltHex+":"+sha256(saltHex+":"+normalizedCode);
  }

  private static boolean matchesRecovery(String normalizedCode,String stored) {
    if(stored==null || !stored.matches("[0-9a-f]{32}:[0-9a-f]{64}")) return false;
    String[] parts=stored.split(":",2);
    return MessageDigest.isEqual(parts[1].getBytes(StandardCharsets.US_ASCII),
        sha256(parts[0]+":"+normalizedCode).getBytes(StandardCharsets.US_ASCII));
  }

  private static String normalizeRecovery(String code) {
    return code==null?"":code.replace("-","").replace(" ","").toUpperCase(Locale.ROOT);
  }

  private static String sha256(String value) {
    try {
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
    } catch(Exception ex) { throw new IllegalStateException("SHA-256 unavailable",ex); }
  }
}

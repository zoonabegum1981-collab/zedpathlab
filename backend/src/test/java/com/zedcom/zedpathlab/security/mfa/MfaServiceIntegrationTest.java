package com.zedcom.zedpathlab.security.mfa;

import static org.assertj.core.api.Assertions.assertThat;

import com.zedcom.zedpathlab.security.AppUser;
import com.zedcom.zedpathlab.security.AppUserRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

@SpringBootTest(properties = {
    "zedpathlab.security.mfa.enabled=true",
    "MFA_ENCRYPTION_KEY_B64=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="
})
class MfaServiceIntegrationTest {
  @Autowired JdbcTemplate jdbc;
  @Autowired MfaService mfa;
  @Autowired TotpService totp;
  @Autowired AppUserRepository users;
  @Autowired PasswordEncoder passwords;

  private UUID tenantId;
  private UUID userId;
  private AppUser user;

  @BeforeEach
  void createIsolatedTenantUser() {
    tenantId=UUID.randomUUID();
    userId=UUID.randomUUID();
    jdbc.update("insert into lab_tenant(id,legal_name,display_name) values(?,?,?)",
        tenantId,"MFA integration test","MFA integration test");
    jdbc.update("insert into app_user(id,tenant_id,email,password_hash,full_name,active,mfa_required) values(?,?,?,?,?,true,false)",
        userId,tenantId,"mfa-"+userId+"@example.test",passwords.encode("test-password-not-for-production"),"MFA Test User");
    user=users.findById(userId).orElseThrow();
  }

  @Test
  void encryptsSecretAndEnablesOnlyAfterVerifiedTotpThenConsumesRecoveryCodeOnce() {
    MfaService.Enrollment enrollment=mfa.beginEnrollment(userId,tenantId);
    String storedPending=jdbc.queryForObject(
        "select pending_secret_ciphertext from user_mfa_credential where user_id=? and tenant_id=?",
        String.class,userId,tenantId);
    assertThat(storedPending).isNotEqualTo(enrollment.secret());

    String enrollmentCode=totp.codeAt(enrollment.secret(),Instant.now().getEpochSecond(),6);
    List<String> recoveryCodes=mfa.confirmEnrollment(userId,tenantId,enrollmentCode);
    assertThat(recoveryCodes).hasSize(10);
    assertThat(mfa.isEnabled(userId,tenantId)).isTrue();

    String storedActive=jdbc.queryForObject(
        "select secret_ciphertext from user_mfa_credential where user_id=? and tenant_id=?",
        String.class,userId,tenantId);
    assertThat(storedActive).isNotEqualTo(enrollment.secret());

    long nextStep=(Instant.now().getEpochSecond()/30)+1;
    String totpCode=totp.codeAt(enrollment.secret(),nextStep*30,6);
    String firstChallenge=mfa.createChallenge(user,"LOGIN");
    assertThat(mfa.verifyLoginChallenge(firstChallenge,totpCode).accepted()).isTrue();
    assertThat(mfa.verifyLoginChallenge(firstChallenge,totpCode).accepted()).isFalse();

    String recoveryChallenge=mfa.createChallenge(user,"LOGIN");
    assertThat(mfa.verifyLoginChallenge(recoveryChallenge,recoveryCodes.get(0)).accepted()).isTrue();
    String replayChallenge=mfa.createChallenge(user,"LOGIN");
    assertThat(mfa.verifyLoginChallenge(replayChallenge,recoveryCodes.get(0)).accepted()).isFalse();
  }

  @Test
  void locksAccountAfterFiveInvalidChallengeAttempts() {
    MfaService.Enrollment enrollment=mfa.beginEnrollment(userId,tenantId);
    String enrollmentCode=totp.codeAt(enrollment.secret(),Instant.now().getEpochSecond(),6);
    mfa.confirmEnrollment(userId,tenantId,enrollmentCode);

    String challenge=mfa.createChallenge(user,"LOGIN");
    for(int i=0;i<5;i++) {
      assertThat(mfa.verifyLoginChallenge(challenge,"not-a-code").accepted()).isFalse();
    }

    String nextChallenge=mfa.createChallenge(user,"LOGIN");
    long nextStep=(Instant.now().getEpochSecond()/30)+1;
    String validCode=totp.codeAt(enrollment.secret(),nextStep*30,6);
    assertThat(mfa.verifyLoginChallenge(nextChallenge,validCode).accepted()).isFalse();
  }
}

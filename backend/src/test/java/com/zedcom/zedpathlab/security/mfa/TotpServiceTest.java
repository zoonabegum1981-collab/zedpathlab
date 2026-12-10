package com.zedcom.zedpathlab.security.mfa;

import static org.assertj.core.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import org.junit.jupiter.api.Test;

class TotpServiceTest {
  private final TotpService totp = new TotpService();
  private static final String RFC_SECRET = Base64.getEncoder().encodeToString(
      "12345678901234567890".getBytes(StandardCharsets.US_ASCII));

  @Test
  void matchesRfc6238Sha1TestVectors() {
    String base32 = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ";
    long[] times = {59, 1_111_111_109L, 1_111_111_111L, 1_234_567_890L, 2_000_000_000L, 20_000_000_000L};
    String[] expected = {"94287082", "07081804", "14050471", "89005924", "69279037", "65353130"};
    for (int i = 0; i < times.length; i++) {
      assertThat(totp.codeAt(base32, times[i], 8)).isEqualTo(expected[i]);
    }
  }

  @Test
  void verifiesSixDigitCodeWithinOneTimeStepOnly() {
    String secret = totp.newSecret();
    Instant now = Instant.ofEpochSecond(1_700_000_010L);
    String code = totp.codeAt(secret, now.getEpochSecond(), 6);
    assertThat(totp.verify(secret, code, now)).isTrue();
    assertThat(totp.verify(secret, code, now.plusSeconds(30))).isTrue();
    assertThat(totp.verify(secret, code, now.plusSeconds(90))).isFalse();
    assertThat(totp.verify(secret, "12x456", now)).isFalse();
  }

  @Test
  void createsRandomSecretsAndProvisioningUri() {
    String first = totp.newSecret();
    String second = totp.newSecret();
    assertThat(first).hasSize(32).isNotEqualTo(second);
    assertThat(totp.provisioningUri("admin@example.test", "ZedPathLab", first))
        .startsWith("otpauth://totp/ZedPathLab:admin%40example.test?")
        .contains("algorithm=SHA1", "digits=6", "period=30");
  }
  @Test
  void exposesMatchedMovingFactorForReplayProtection() {
    String secret = totp.newSecret();
    Instant now = Instant.ofEpochSecond(1_700_000_010L);
    long step = now.getEpochSecond() / 30;
    String code = totp.codeAt(secret, now.getEpochSecond(), 6);
    assertThat(totp.matchingStep(secret, code, now)).isEqualTo(step);
    assertThat(totp.matchingStep(secret, "abcdef", now)).isEqualTo(-1);
  }

}

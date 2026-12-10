package com.zedcom.zedpathlab.security.mfa;

import static org.assertj.core.api.Assertions.*;

import java.util.Base64;
import org.junit.jupiter.api.Test;

class MfaSecretCipherTest {
  private final String key = Base64.getEncoder().encodeToString(new byte[32]);

  @Test
  void encryptsAndDecryptsWithRandomizedAuthenticatedEnvelope() {
    MfaSecretCipher cipher = new MfaSecretCipher(key);
    String one = cipher.encrypt("JBSWY3DPEHPK3PXP");
    String two = cipher.encrypt("JBSWY3DPEHPK3PXP");
    assertThat(one).isNotEqualTo(two);
    assertThat(cipher.decrypt(one)).isEqualTo("JBSWY3DPEHPK3PXP");
  }

  @Test
  void rejectsTamperedCiphertextAndInvalidKey() {
    MfaSecretCipher cipher = new MfaSecretCipher(key);
    String encrypted = cipher.encrypt("secret");
    char replacement = encrypted.charAt(18) == 'A' ? 'B' : 'A';
    String tampered = encrypted.substring(0, 18) + replacement + encrypted.substring(19);
    assertThatThrownBy(() -> cipher.decrypt(tampered)).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new MfaSecretCipher("not-a-32-byte-key")).isInstanceOf(IllegalStateException.class);
  }
}

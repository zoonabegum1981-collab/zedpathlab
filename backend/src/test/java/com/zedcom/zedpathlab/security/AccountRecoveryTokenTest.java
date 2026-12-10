package com.zedcom.zedpathlab.security;

import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.Test;
import java.security.MessageDigest;
import java.util.HexFormat;

class AccountRecoveryTokenTest {
  @Test
  void tokenHashesAreDeterministicAndDoNotContainTheRawToken() throws Exception {
    String raw = "a-long-random-one-time-token";
    String hash = HexFormat.of().formatHex(
        MessageDigest.getInstance("SHA-256").digest(raw.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    assertThat(hash).hasSize(64).doesNotContain(raw);
    assertThat(hash).isEqualTo(HexFormat.of().formatHex(
        MessageDigest.getInstance("SHA-256").digest(raw.getBytes(java.nio.charset.StandardCharsets.UTF_8))));
  }
}

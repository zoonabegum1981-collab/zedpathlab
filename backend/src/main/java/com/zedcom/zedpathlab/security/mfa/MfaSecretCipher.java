package com.zedcom.zedpathlab.security.mfa;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/** AES-256-GCM envelope encryption for TOTP secrets. Store only the returned encoded envelope. */
public final class MfaSecretCipher {
  private static final byte[] AAD = "zedpathlab:mfa:totp:v1".getBytes(StandardCharsets.UTF_8);
  private static final int NONCE_BYTES = 12;
  private static final int TAG_BITS = 128;
  private final byte[] key;
  private final SecureRandom random = new SecureRandom();

  public MfaSecretCipher(String base64Key) {
    try {
      this.key = Base64.getDecoder().decode(base64Key == null ? "" : base64Key);
    } catch (IllegalArgumentException ex) {
      throw new IllegalStateException("MFA_ENCRYPTION_KEY_B64 must be valid Base64", ex);
    }
    if (this.key.length != 32) {
      Arrays.fill(this.key, (byte) 0);
      throw new IllegalStateException("MFA_ENCRYPTION_KEY_B64 must decode to exactly 32 bytes");
    }
  }

  public String encrypt(String plaintext) {
    if (plaintext == null || plaintext.isBlank()) throw new IllegalArgumentException("MFA secret is required");
    byte[] nonce = new byte[NONCE_BYTES];
    random.nextBytes(nonce);
    try {
      Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
      cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(TAG_BITS, nonce));
      cipher.updateAAD(AAD);
      byte[] encrypted = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
      byte[] envelope = new byte[nonce.length + encrypted.length];
      System.arraycopy(nonce, 0, envelope, 0, nonce.length);
      System.arraycopy(encrypted, 0, envelope, nonce.length, encrypted.length);
      return Base64.getUrlEncoder().withoutPadding().encodeToString(envelope);
    } catch (GeneralSecurityException ex) {
      throw new IllegalStateException("MFA secret encryption failed", ex);
    }
  }

  public String decrypt(String envelope) {
    if (envelope == null || envelope.isBlank()) throw new IllegalArgumentException("Encrypted MFA secret is required");
    final byte[] bytes;
    try {
      bytes = Base64.getUrlDecoder().decode(envelope);
    } catch (IllegalArgumentException ex) {
      throw new IllegalArgumentException("Invalid encrypted MFA secret", ex);
    }
    if (bytes.length <= NONCE_BYTES + 16) throw new IllegalArgumentException("Invalid encrypted MFA secret");
    byte[] nonce = Arrays.copyOfRange(bytes, 0, NONCE_BYTES);
    byte[] ciphertext = Arrays.copyOfRange(bytes, NONCE_BYTES, bytes.length);
    try {
      Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
      cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(TAG_BITS, nonce));
      cipher.updateAAD(AAD);
      return new String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8);
    } catch (GeneralSecurityException ex) {
      throw new IllegalArgumentException("Encrypted MFA secret failed authentication", ex);
    }
  }
}

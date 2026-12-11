package com.zedcom.zedpathlab.security.mfa;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Locale;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Component;

/** RFC 6238 TOTP using HMAC-SHA1, a 30-second step and six-digit user codes. */
@Component
public class TotpService {
  private static final String BASE32 = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
  private static final int SECRET_BYTES = 20;
  private static final long STEP_SECONDS = 30;
  private static final SecureRandom RANDOM = new SecureRandom();

  public String newSecret() {
    byte[] bytes = new byte[SECRET_BYTES];
    RANDOM.nextBytes(bytes);
    return encodeBase32(bytes);
  }

  public String provisioningUri(String accountName, String issuer, String secret) {
    if (accountName == null || accountName.isBlank() || issuer == null || issuer.isBlank()) {
      throw new IllegalArgumentException("Account name and issuer are required");
    }
    decodeBase32(secret);
    String label = urlEncode(issuer) + ":" + urlEncode(accountName);
    return "otpauth://totp/" + label + "?secret=" + secret + "&issuer=" + urlEncode(issuer)
        + "&algorithm=SHA1&digits=6&period=30";
  }

  public boolean verify(String secret, String submittedCode, Instant now) {
    return matchingStep(secret, submittedCode, now) >= 0;
  }

  /** Returns the matched moving factor so callers can atomically reject TOTP replay. */
  public long matchingStep(String secret, String submittedCode, Instant now) {
    if (submittedCode == null || !submittedCode.matches("[0-9]{6}") || now == null) return -1;
    byte[] submitted = submittedCode.getBytes(StandardCharsets.US_ASCII);
    long counter = Math.floorDiv(now.getEpochSecond(), STEP_SECONDS);
    for (long offset = -1; offset <= 1; offset++) {
      long candidate = counter + offset;
      if (candidate < 0) continue;
      byte[] expected = codeBytes(secret, candidate, 6);
      if (MessageDigest.isEqual(expected, submitted)) return candidate;
    }
    return -1;
  }

  /** Exposed for deterministic RFC 6238 conformance tests; production verification uses six digits. */
  public String codeAt(String secret, long epochSeconds, int digits) {
    if (epochSeconds < 0 || digits < 6 || digits > 8) {
      throw new IllegalArgumentException("Invalid TOTP timestamp or digit count");
    }
    return new String(codeBytes(secret, epochSeconds / STEP_SECONDS, digits), StandardCharsets.US_ASCII);
  }

  private byte[] codeBytes(String secret, long counter, int digits) {
    try {
      byte[] key = decodeBase32(secret);
      byte[] message = new byte[8];
      for (int i = 7; i >= 0; i--) {
        message[i] = (byte) counter;
        counter >>>= 8;
      }
      Mac mac = Mac.getInstance("HmacSHA1");
      mac.init(new SecretKeySpec(key, "HmacSHA1"));
      byte[] hash = mac.doFinal(message);
      int offset = hash[hash.length - 1] & 0x0f;
      int binary = ((hash[offset] & 0x7f) << 24)
          | ((hash[offset + 1] & 0xff) << 16)
          | ((hash[offset + 2] & 0xff) << 8)
          | (hash[offset + 3] & 0xff);
      int modulus = digits == 6 ? 1_000_000 : digits == 7 ? 10_000_000 : 100_000_000;
      String value = Integer.toString(binary % modulus);
      return ("0".repeat(digits - value.length()) + value).getBytes(StandardCharsets.US_ASCII);
    } catch (GeneralSecurityException ex) {
      throw new IllegalStateException("TOTP cryptographic operation failed", ex);
    }
  }

  private static byte[] decodeBase32(String input) {
    if (input == null || input.isBlank()) throw new IllegalArgumentException("TOTP secret is required");
    String value = input.replace("=", "").replace(" ", "").toUpperCase(Locale.ROOT);
    java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
    int buffer = 0, bits = 0;
    for (char c : value.toCharArray()) {
      int digit = BASE32.indexOf(c);
      if (digit < 0) throw new IllegalArgumentException("Invalid Base32 TOTP secret");
      buffer = (buffer << 5) | digit;
      bits += 5;
      if (bits >= 8) {
        out.write((buffer >>> (bits - 8)) & 0xff);
        bits -= 8;
      }
    }
    if (bits > 0 && (buffer & ((1 << bits) - 1)) != 0) {
      throw new IllegalArgumentException("Invalid Base32 TOTP padding bits");
    }
    byte[] decoded = out.toByteArray();
    if (decoded.length < 16) throw new IllegalArgumentException("TOTP secret must contain at least 128 bits");
    return decoded;
  }

  private static String encodeBase32(byte[] input) {
    StringBuilder out = new StringBuilder();
    int buffer = 0, bits = 0;
    for (byte b : input) {
      buffer = (buffer << 8) | (b & 0xff);
      bits += 8;
      while (bits >= 5) {
        out.append(BASE32.charAt((buffer >>> (bits - 5)) & 31));
        bits -= 5;
      }
    }
    if (bits > 0) out.append(BASE32.charAt((buffer << (5 - bits)) & 31));
    return out.toString();
  }

  private static String urlEncode(String value) {
    return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
  }
}

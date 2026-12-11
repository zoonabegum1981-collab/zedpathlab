package com.zedcom.zedpathlab.security.mfa;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnProperty(prefix = "zedpathlab.security.mfa", name = "enabled", havingValue = "true")
public class MfaCryptoConfiguration {
  @Bean
  MfaSecretCipher mfaSecretCipher(@Value("${MFA_ENCRYPTION_KEY_B64:}") String key) {
    return new MfaSecretCipher(key);
  }
}

package com.zedcom.zedpathlab.security;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {
  @Bean
  SecretKey jwtSecretKey(@Value("${JWT_SECRET:}") String secret) {
    if (secret.length() < 32) throw new IllegalStateException("JWT_SECRET must be configured with at least 32 characters");
    return new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
  }

  @Bean JwtEncoder jwtEncoder(SecretKey key) {
    return new NimbusJwtEncoder(new com.nimbusds.jose.jwk.source.ImmutableSecret<>(key));
  }

  @Bean JwtDecoder jwtDecoder(SecretKey key, AppUserRepository users,
      @Value("${zedpathlab.security.mfa.enabled:false}") boolean mfaEnabled) {
    JwtDecoder signatureDecoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
    return token -> {
      Jwt jwt = signatureDecoder.decode(token);
      try {
        java.util.UUID userId = java.util.UUID.fromString(jwt.getSubject());
        java.util.UUID tenantId = java.util.UUID.fromString(jwt.getClaimAsString("tenant_id"));
        Integer tokenVersion = jwt.getClaim("token_version");
        AppUser user = users.findById(userId).orElseThrow(() -> new JwtException("Invalid bearer token"));
        boolean privileged = user.isMfaRequired() || user.getRoles().stream().map(AppRole::getCode)
            .anyMatch(code -> List.of("LAB_ADMIN", "LAB_MANAGER", "PATHOLOGIST", "QUALITY_MANAGER").contains(code));
        Boolean mfaAuthenticated = jwt.getClaim("mfa");
        if (!user.isActive() || !user.getTenantId().equals(tenantId) || tokenVersion == null || tokenVersion != user.getTokenVersion()
            || (mfaEnabled && privileged && !Boolean.TRUE.equals(mfaAuthenticated))) {
          throw new JwtException("Invalid bearer token");
        }
        return jwt;
      } catch (IllegalArgumentException ex) {
        throw new JwtException("Invalid bearer token", ex);
      }
    };
  }

  @Bean PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(12); }

  @Bean
  SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
    JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
    authorities.setAuthoritiesClaimName("permissions");
    authorities.setAuthorityPrefix("");
    JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
    converter.setJwtGrantedAuthoritiesConverter(authorities);
    return http.csrf(csrf -> csrf.disable())
      .cors(Customizer.withDefaults())
      .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
      .authorizeHttpRequests(a -> a.requestMatchers("/api/auth/login", "/api/auth/recovery/**", "/api/auth/mfa/challenge", "/api/auth/mfa/setup/**", "/api/licenses/verify", "/api/public/reports/access", "/api/health", "/actuator/health/**").permitAll().anyRequest().authenticated())
      .oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(converter)))
      .build();
  }

  @Bean
  CorsConfigurationSource corsConfigurationSource(
      @Value("${zedpathlab.security.allowed-origin-patterns:http://localhost:*,http://127.0.0.1:*}") String configuredOrigins) {
    List<String> origins = Arrays.stream(configuredOrigins.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    CorsConfiguration c = new CorsConfiguration();
    c.setAllowedOriginPatterns(origins);
    c.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
    c.setAllowedHeaders(List.of("Authorization", "Content-Type"));
    c.setAllowCredentials(false);
    UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
    source.registerCorsConfiguration("/api/**", c);
    return source;
  }
}
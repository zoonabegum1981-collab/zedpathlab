package com.zedcom.zedpathlab.security;

import com.zedcom.zedpathlab.audit.AuditService;
import com.zedcom.zedpathlab.security.mfa.MfaService;
import org.springframework.beans.factory.annotation.Value;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
  private final AppUserRepository users;
  private final PasswordEncoder passwords;
  private final JwtEncoder encoder;
  private final AuditService audit;
  private final MfaService mfa;
  private final boolean mfaEnabled;

  public AuthController(AppUserRepository users, PasswordEncoder passwords, JwtEncoder encoder, AuditService audit, MfaService mfa, @Value("${zedpathlab.security.mfa.enabled:false}") boolean mfaEnabled) {
    this.users = users;
    this.passwords = passwords;
    this.encoder = encoder;
    this.audit = audit;
    this.mfa = mfa;
    this.mfaEnabled = mfaEnabled;
  }

  public record LoginRequest(@NotNull UUID tenantId, @Email @NotBlank String email, @NotBlank String password) {}
  public record LoginResponse(String accessToken, String tokenType, long expiresIn, String displayName) {}

  @PostMapping("/login")
  public ResponseEntity<?> login(@Valid @RequestBody LoginRequest request) {
    Optional<AppUser> found = users.findByTenantIdAndEmailIgnoreCase(request.tenantId(), request.email());
    if (found.isEmpty() || !found.get().isActive() || !passwords.matches(request.password(), found.get().getPasswordHash())) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Invalid credentials"));
    }
    AppUser user = found.get();
    if (user.getRoles().stream().anyMatch(role -> !user.getTenantId().equals(role.getTenantId()))) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Invalid credentials"));
    }

    boolean privileged = user.isMfaRequired() || user.getRoles().stream()
        .map(AppRole::getCode)
        .anyMatch(code -> Set.of("LAB_ADMIN", "LAB_MANAGER", "PATHOLOGIST", "QUALITY_MANAGER").contains(code));
    if (mfaEnabled && privileged) {
      boolean enrolled = mfa.isEnabled(user.getId(), user.getTenantId());
      String purpose = enrolled ? "LOGIN" : "SETUP";
      String challenge = mfa.createChallenge(user, purpose);
      return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(Map.of("mfaRequired", enrolled, "mfaSetupRequired", !enrolled,
          "challengeToken", challenge, "expiresIn", 300L));
    }

    Instant now = Instant.now();
    long ttl = 900;
    List<String> permissions = user.getRoles().stream()
        .flatMap(role -> role.getPermissions().stream())
        .map(AppPermission::getCode).distinct().sorted().collect(Collectors.toList());
    JwtClaimsSet claims = JwtClaimsSet.builder()
        .issuer("zedpathlab").issuedAt(now).expiresAt(now.plusSeconds(ttl))
        .subject(user.getId().toString())
        .claim("tenant_id", user.getTenantId().toString())
        .claim("token_version", user.getTokenVersion())
        .claim("permissions", permissions).build();
    JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
    String token = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new LoginResponse(token, "Bearer", ttl, user.getFullName()));
  }

  @Transactional
  @PostMapping("/logout-all")
  public ResponseEntity<Void> logoutAll(@AuthenticationPrincipal Jwt jwt) {
    UUID userId = UUID.fromString(jwt.getSubject());
    UUID tenantId = UUID.fromString(jwt.getClaimAsString("tenant_id"));
    int updated = users.incrementTokenVersion(userId, tenantId);
    if (updated != 1) {
      throw new IllegalStateException("Authenticated user could not be updated for session revocation");
    }
    audit.record(tenantId, userId, "AUTH_LOGOUT_ALL", "APP_USER", userId);
    return ResponseEntity.noContent().build();
  }
}

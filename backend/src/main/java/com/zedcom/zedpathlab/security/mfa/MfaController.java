package com.zedcom.zedpathlab.security.mfa;

import com.zedcom.zedpathlab.security.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth/mfa")
public class MfaController {
  private final MfaService mfa;
  private final AppUserRepository users;
  private final JwtEncoder encoder;
  private final boolean enabled;

  public MfaController(MfaService mfa,AppUserRepository users,JwtEncoder encoder,
      @Value("${zedpathlab.security.mfa.enabled:false}") boolean enabled) {
    this.mfa=mfa;this.users=users;this.encoder=encoder;this.enabled=enabled;
  }

  public record SetupRequest(@NotBlank String challengeToken) {}
  public record CodeRequest(@NotBlank String challengeToken,@NotBlank String code) {}
  public record EnrollCodeRequest(@NotBlank String code) {}
  public record EnrollmentResponse(String secret,String provisioningUri) {}
  public record LoginResponse(String accessToken,String tokenType,long expiresIn,String displayName,List<String> recoveryCodes) {}

  @PostMapping("/setup/start")
  public ResponseEntity<?> setupStart(@Valid @RequestBody SetupRequest request) {
    if(!enabled) return ResponseEntity.status(404).body(Map.of("error","MFA is not enabled"));
    try {
      MfaService.Challenge challenge=mfa.validateSetupChallenge(request.challengeToken());
      return ResponseEntity.ok(mfa.beginEnrollment(challenge.userId(),challenge.tenantId()));
    } catch(IllegalArgumentException ex) {
      return ResponseEntity.status(401).body(Map.of("error","MFA setup session is invalid or expired"));
    }
  }

  @PostMapping("/setup/confirm")
  public ResponseEntity<?> setupConfirm(@Valid @RequestBody CodeRequest request) {
    if(!enabled) return ResponseEntity.status(404).body(Map.of("error","MFA is not enabled"));
    try {
      MfaService.Challenge challenge=mfa.validateSetupChallenge(request.challengeToken());
      List<String> recovery=mfa.confirmEnrollment(challenge.userId(),challenge.tenantId(),request.code());
      mfa.consumeSetupChallenge(request.challengeToken());
      AppUser user=users.findById(challenge.userId()).orElseThrow();
      return ResponseEntity.ok(issue(user,recovery));
    } catch(IllegalArgumentException ex) {
      return ResponseEntity.status(401).body(Map.of("error",ex.getMessage()));
    }
  }

  @PostMapping("/challenge")
  public ResponseEntity<?> challenge(@Valid @RequestBody CodeRequest request) {
    if(!enabled) return ResponseEntity.status(404).body(Map.of("error","MFA is not enabled"));
    MfaService.Verification result=mfa.verifyLoginChallenge(request.challengeToken(),request.code());
    if(!result.accepted()) return ResponseEntity.status(401).body(Map.of("error","Authenticator or recovery code is invalid, expired, or temporarily locked"));
    MfaService.Challenge challenge;
    // The challenge has been consumed; resolve the account through the tenant-scoped token record is intentionally not possible.
    // MfaService returns identity in a separate validated lookup to avoid trusting client-supplied user identifiers.
    AppUser user=mfa.userForConsumedChallenge(request.challengeToken()).orElse(null);
    if(user==null) return ResponseEntity.status(401).body(Map.of("error","MFA session is invalid"));
    return ResponseEntity.ok(issue(user,List.of()));
  }

  @PostMapping("/enrollment/start")
  public ResponseEntity<?> enrollmentStart(@AuthenticationPrincipal Jwt jwt) {
    if(!enabled) return ResponseEntity.status(404).body(Map.of("error","MFA is not enabled"));
    UUID userId=UUID.fromString(jwt.getSubject());
    UUID tenantId=UUID.fromString(jwt.getClaimAsString("tenant_id"));
    AppUser user=users.findById(userId).orElseThrow();
    return ResponseEntity.ok(mfa.beginEnrollment(userId,tenantId));
  }

  @PostMapping("/enrollment/confirm")
  public ResponseEntity<?> enrollmentConfirm(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody EnrollCodeRequest request) {
    if(!enabled) return ResponseEntity.status(404).body(Map.of("error","MFA is not enabled"));
    UUID userId=UUID.fromString(jwt.getSubject());
    UUID tenantId=UUID.fromString(jwt.getClaimAsString("tenant_id"));
    try {
      List<String> codes=mfa.confirmEnrollment(userId,tenantId,request.code());
      return ResponseEntity.ok(Map.of("enabled",true,"recoveryCodes",codes));
    } catch(IllegalArgumentException ex) {
      return ResponseEntity.badRequest().body(Map.of("error",ex.getMessage()));
    }
  }

  private LoginResponse issue(AppUser user,List<String> recovery) {
    Instant now=Instant.now();long ttl=900;
    List<String> permissions=user.getRoles().stream().flatMap(r->r.getPermissions().stream())
      .map(AppPermission::getCode).distinct().sorted().collect(Collectors.toList());
    JwtClaimsSet claims=JwtClaimsSet.builder().issuer("zedpathlab").issuedAt(now).expiresAt(now.plusSeconds(ttl))
      .subject(user.getId().toString()).claim("tenant_id",user.getTenantId().toString())
      .claim("token_version",user.getTokenVersion()).claim("permissions",permissions).build();
    String token=encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(),claims)).getTokenValue();
    return new LoginResponse(token,"Bearer",ttl,user.getFullName(),recovery);
  }
}

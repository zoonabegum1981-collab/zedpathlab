package com.zedcom.zedpathlab.licensing;
import jakarta.validation.Valid;import jakarta.validation.constraints.*;import java.util.*;import org.springframework.http.*;import org.springframework.security.access.prepost.PreAuthorize;import org.springframework.security.core.annotation.AuthenticationPrincipal;import org.springframework.security.oauth2.jwt.Jwt;import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api")
public class LicenseController{
 private final LicenseService service;private final LicenseRecordRepository records;public LicenseController(LicenseService s,LicenseRecordRepository r){service=s;records=r;}
 public record IssueRequest(@NotBlank String plan,@NotBlank String term){}
 public record VerifyRequest(@NotBlank @Size(max=12000) String licenseKey){}
 public record LicenseView(UUID id,String plan,String term,String status,java.time.Instant issuedAt,java.time.Instant expiresAt,String licenseKey){}
 @PostMapping("/admin/licenses") @PreAuthorize("hasAuthority('LICENSE_ADMIN')") public ResponseEntity<LicenseView> issue(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody IssueRequest request){UUID tenant=UUID.fromString(jwt.getClaimAsString("tenant_id"));LicenseRecord r=service.issue(tenant,request.plan(),request.term(),UUID.fromString(jwt.getSubject()));return ResponseEntity.status(HttpStatus.CREATED).body(new LicenseView(r.getId(),r.getPlan(),r.getTerm(),r.getStatus(),r.getIssuedAt(),r.getExpiresAt(),r.getLicenseKey()));}
 @GetMapping("/admin/licenses") @PreAuthorize("hasAuthority('LICENSE_ADMIN')") public List<LicenseView> list(@AuthenticationPrincipal Jwt jwt){UUID tenant=UUID.fromString(jwt.getClaimAsString("tenant_id"));return records.findAllByTenantIdOrderByIssuedAtDesc(tenant).stream().map(r->new LicenseView(r.getId(),r.getPlan(),r.getTerm(),r.getStatus(),r.getIssuedAt(),r.getExpiresAt(),r.getLicenseKey())).toList();}
 @PostMapping("/licenses/verify") public Map<String,Object> verify(@Valid @RequestBody VerifyRequest request){return service.verify(request.licenseKey());}
 @PostMapping("/admin/licenses/{id}/revoke") @PreAuthorize("hasAuthority('LICENSE_ADMIN')") public ResponseEntity<Void> revoke(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id){return service.revoke(id,UUID.fromString(jwt.getClaimAsString("tenant_id")))?ResponseEntity.noContent().build():ResponseEntity.notFound().build();}
}
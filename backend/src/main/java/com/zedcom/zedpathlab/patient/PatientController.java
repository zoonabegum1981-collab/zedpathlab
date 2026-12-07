package com.zedcom.zedpathlab.patient;
import jakarta.validation.Valid;import jakarta.validation.constraints.*;
import java.time.*;import java.util.*;
import org.springframework.data.domain.*;import org.springframework.http.*;import org.springframework.security.oauth2.jwt.Jwt;import org.springframework.security.core.annotation.AuthenticationPrincipal;import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/patients")
public class PatientController {
 private final PatientRepository patients;public PatientController(PatientRepository patients){this.patients=patients;}
 public record PatientRequest(@NotBlank @Size(max=40) String patientNumber,@NotBlank @Size(max=180) String fullName,LocalDate dateOfBirth,@Size(max=30) String sexAtBirth,@Pattern(regexp="^$|^\\+[1-9][0-9]{7,14}$") String phoneE164,@Email @Size(max=254) String email){}
 public record PatientResponse(UUID id,String patientNumber,String fullName,LocalDate dateOfBirth,String sexAtBirth,String phoneE164,String email,Instant createdAt){}
 private PatientResponse view(Patient p){return new PatientResponse(p.getId(),p.getPatientNumber(),p.getFullName(),p.getDateOfBirth(),p.getSexAtBirth(),p.getPhoneE164(),p.getEmail(),p.getCreatedAt());}
 @GetMapping public Page<PatientResponse> list(@AuthenticationPrincipal Jwt jwt,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="25") int size){
  if(page<0||size<1||size>100)throw new IllegalArgumentException("Invalid pagination");UUID tenant=UUID.fromString(jwt.getClaimAsString("tenant_id"));return patients.findAllByTenantId(tenant,PageRequest.of(page,size,Sort.by("createdAt").descending())).map(this::view);
 }
 @PostMapping public ResponseEntity<PatientResponse> create(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody PatientRequest r){
  UUID tenant=UUID.fromString(jwt.getClaimAsString("tenant_id"));if(patients.existsByTenantIdAndPatientNumber(tenant,r.patientNumber()))return ResponseEntity.status(HttpStatus.CONFLICT).build();
  Patient p=patients.save(new Patient(tenant,r.patientNumber(),r.fullName(),r.dateOfBirth(),r.sexAtBirth(),r.phoneE164(),r.email()));return ResponseEntity.status(HttpStatus.CREATED).body(view(p));
 }
 @GetMapping("/{id}") public ResponseEntity<PatientResponse> get(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id){
  UUID tenant=UUID.fromString(jwt.getClaimAsString("tenant_id"));return patients.findByIdAndTenantId(id,tenant).map(p->ResponseEntity.ok(view(p))).orElseGet(()->ResponseEntity.notFound().build());
 }
}
package com.zedcom.zedpathlab.licensing;
import jakarta.persistence.*;import java.time.Instant;import java.util.UUID;
@Entity @Table(name="license_record")
public class LicenseRecord{
 @Id private UUID id;
 @Column(name="tenant_id",nullable=false) private UUID tenantId;
 @Column(nullable=false) private String plan;
 @Column(nullable=false) private String term;
 @Column(nullable=false) private String status;
 @Column(name="issued_at",nullable=false) private Instant issuedAt;
 @Column(name="expires_at") private Instant expiresAt;
 @Column(name="license_key",nullable=false,columnDefinition="text") private String licenseKey;
 @Column(nullable=false,columnDefinition="text") private String signature;
 @Column(name="created_by") private UUID createdBy;
 protected LicenseRecord(){}
 public LicenseRecord(UUID id,UUID tenant,String plan,String term,Instant issued,Instant expires,String key,String signature,UUID actor){this.id=id;tenantId=tenant;this.plan=plan;this.term=term;issuedAt=issued;expiresAt=expires;licenseKey=key;this.signature=signature;createdBy=actor;status="ACTIVE";}
 public UUID getId(){return id;}public UUID getTenantId(){return tenantId;}public String getPlan(){return plan;}public String getTerm(){return term;}public String getStatus(){return status;}public Instant getIssuedAt(){return issuedAt;}public Instant getExpiresAt(){return expiresAt;}public String getLicenseKey(){return licenseKey;}
 public void revoke(){status="REVOKED";}
}
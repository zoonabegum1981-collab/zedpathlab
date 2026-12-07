package com.zedcom.zedpathlab.licensing;
import java.nio.charset.StandardCharsets;import java.security.*;import java.security.spec.*;import java.time.*;import java.util.*;import org.springframework.beans.factory.annotation.Value;import org.springframework.stereotype.Service;import org.springframework.transaction.annotation.Transactional;
@Service
public class LicenseService{
 private final LicenseRecordRepository records;private final String privateKeyB64;private final String publicKeyB64;
 public LicenseService(LicenseRecordRepository records,@Value("${LICENSE_PRIVATE_KEY_B64:}") String privateKeyB64,@Value("${LICENSE_PUBLIC_KEY_B64:}") String publicKeyB64){this.records=records;this.privateKeyB64=privateKeyB64;this.publicKeyB64=publicKeyB64;}
 private PrivateKey privateKey(){try{if(privateKeyB64.isBlank())throw new IllegalStateException("LICENSE_PRIVATE_KEY_B64 is not configured");return KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(privateKeyB64)));}catch(GeneralSecurityException e){throw new IllegalStateException("Invalid RSA private key configuration",e);}}
 private PublicKey publicKey(){try{if(publicKeyB64.isBlank())throw new IllegalStateException("LICENSE_PUBLIC_KEY_B64 is not configured");return KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(publicKeyB64)));}catch(GeneralSecurityException e){throw new IllegalStateException("Invalid RSA public key configuration",e);}}
 @Transactional public LicenseRecord issue(UUID tenant,String plan,String term,UUID actor){
  String p=plan.toUpperCase(Locale.ROOT),t=term.toUpperCase(Locale.ROOT);if(!Set.of("STARTER","PROFESSIONAL","ENTERPRISE").contains(p)||!Set.of("TRIAL","MONTHLY","YEARLY","LIFETIME").contains(t))throw new IllegalArgumentException("Unsupported license plan or term");
  Instant issued=Instant.now(),expires=switch(t){case "TRIAL"->issued.plus(Duration.ofDays(15));case "MONTHLY"->issued.plus(Duration.ofDays(30));case "YEARLY"->issued.plus(Duration.ofDays(365));default->null;};
  UUID id=UUID.randomUUID();String payload=String.join("|",id.toString(),tenant.toString(),p,t,Long.toString(issued.getEpochSecond()),expires==null?"0":Long.toString(expires.getEpochSecond()));
  try{Signature signer=Signature.getInstance("SHA256withRSA");signer.initSign(privateKey());signer.update(payload.getBytes(StandardCharsets.UTF_8));String signature=Base64.getUrlEncoder().withoutPadding().encodeToString(signer.sign());String token=Base64.getUrlEncoder().withoutPadding().encodeToString(payload.getBytes(StandardCharsets.UTF_8))+"."+signature;return records.save(new LicenseRecord(id,tenant,p,t,issued,expires,token,signature,actor));}catch(GeneralSecurityException e){throw new IllegalStateException("Unable to sign license",e);}
 }
 public Map<String,Object> verify(String token){
  try{String[] parts=token.split("\\.",-1);if(parts.length!=2)return Map.of("valid",false);String payload=new String(Base64.getUrlDecoder().decode(parts[0]),StandardCharsets.UTF_8);Signature verifier=Signature.getInstance("SHA256withRSA");verifier.initVerify(publicKey());verifier.update(payload.getBytes(StandardCharsets.UTF_8));if(!verifier.verify(Base64.getUrlDecoder().decode(parts[1])))return Map.of("valid",false);
   String[] f=payload.split("\\|",-1);if(f.length!=6)return Map.of("valid",false);UUID id=UUID.fromString(f[0]);UUID tenant=UUID.fromString(f[1]);long expiry=Long.parseLong(f[5]);Optional<LicenseRecord> record=records.findById(id);
   if(record.isEmpty()||!record.get().getLicenseKey().equals(token)||!record.get().getTenantId().equals(tenant)||!record.get().getPlan().equals(f[2])||!record.get().getTerm().equals(f[3])||!"ACTIVE".equals(record.get().getStatus()))return Map.of("valid",false);
   long storedExpiry=record.get().getExpiresAt()==null?0:record.get().getExpiresAt().getEpochSecond();if(storedExpiry!=expiry)return Map.of("valid",false);
   boolean active=expiry==0||Instant.now().getEpochSecond()<expiry;return Map.of("valid",active,"tenantId",f[1],"plan",f[2],"term",f[3],"expiresAt",expiry==0?"LIFETIME":Instant.ofEpochSecond(expiry).toString());
  }catch(Exception e){return Map.of("valid",false);}
 }
 @Transactional public boolean revoke(UUID id,UUID tenant){return records.findById(id).filter(r->r.getTenantId().equals(tenant)).map(r->{r.revoke();records.save(r);return true;}).orElse(false);}
}

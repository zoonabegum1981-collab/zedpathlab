package com.zedcom.zedpathlab.reports;
import java.nio.charset.StandardCharsets;import java.security.*;import java.time.Duration;import java.util.*;import org.springframework.jdbc.core.JdbcTemplate;import org.springframework.stereotype.Service;
@Service
public class ReportAccessService{
 public record Grant(UUID tenantId,UUID patientId,UUID orderId){}
 private final JdbcTemplate jdbc;private final SecureRandom random=new SecureRandom();
 public ReportAccessService(JdbcTemplate jdbc){this.jdbc=jdbc;}
 public String issue(UUID tenant,UUID patient,UUID order){byte[] bytes=new byte[32];random.nextBytes(bytes);String token=Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);String hash=hash(token);jdbc.update("insert into report_access_token(id,tenant_id,patient_id,order_id,token_hash,expires_at) values(?,?,?,?,?,now()+interval '15 minutes')",UUID.randomUUID(),tenant,patient,order,hash);return token;}
 public Optional<Grant> consume(String token){if(token==null||token.length()>200)return Optional.empty();List<Grant> grants=jdbc.query("update report_access_token set used_at=now() where token_hash=? and expires_at>now() and used_at is null and revoked_at is null returning tenant_id,patient_id,order_id",(rs,n)->new Grant((UUID)rs.getObject("tenant_id"),(UUID)rs.getObject("patient_id"),(UUID)rs.getObject("order_id")),hash(token));return grants.stream().findFirst();}
 private String hash(String token){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));}catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}}
}

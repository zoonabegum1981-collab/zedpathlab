package com.zedcom.zedpathlab.security;

import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** Explicit, one-time first-lab bootstrap. Disable the flag immediately after use. */
@Component
@ConditionalOnProperty(prefix="zedpathlab.bootstrap-admin",name="enabled",havingValue="true")
public class InitialAdminBootstrap implements ApplicationRunner {
 private static final Logger log=LoggerFactory.getLogger(InitialAdminBootstrap.class);
 private final JdbcTemplate jdbc;private final PasswordEncoder encoder;private final Environment env;private final TransactionTemplate tx;
 public InitialAdminBootstrap(JdbcTemplate jdbc,PasswordEncoder encoder,Environment env,TransactionTemplate tx){this.jdbc=jdbc;this.encoder=encoder;this.env=env;this.tx=tx;}
 private String required(String key){String value=env.getProperty(key);if(value==null||value.isBlank())throw new IllegalStateException("Missing required bootstrap setting: "+key);return value;}
 @Override public void run(ApplicationArguments args){
  String lab=required("BOOTSTRAP_LAB_NAME"),email=required("BOOTSTRAP_ADMIN_EMAIL").trim().toLowerCase(),name=required("BOOTSTRAP_ADMIN_FULL_NAME"),password=required("BOOTSTRAP_ADMIN_PASSWORD");
  if(password.length()<14)throw new IllegalStateException("Bootstrap admin password must be at least 14 characters");
  Integer exists=jdbc.queryForObject("select count(*) from app_user where email=?",Integer.class,email);
  if(exists!=null&&exists>0)throw new IllegalStateException("An account with this email already exists; disable bootstrap rather than creating another administrator");
  UUID tenant=UUID.randomUUID(),role=UUID.randomUUID(),user=UUID.randomUUID();
  tx.executeWithoutResult(status->{
   jdbc.update("insert into lab_tenant(id,legal_name,display_name) values(?,?,?)",tenant,lab,lab);
   jdbc.update("insert into app_role(id,tenant_id,code,name) values(?,?,?,?)",role,tenant,"LAB_ADMIN","Laboratory Administrator");
   jdbc.update("insert into app_user(id,tenant_id,email,password_hash,full_name,active,mfa_required) values(?,?,?,?,?,true,false)",user,tenant,email,encoder.encode(password),name);
   jdbc.update("insert into user_role(user_id,role_id) values(?,?)",user,role);
   jdbc.update("insert into role_permission(role_id,permission_id) select ?,id from app_permission",role);
  });
  log.warn("Initial ZedPathLab administrator created for tenant {}. Disable zedpathlab.bootstrap-admin.enabled and remove bootstrap credentials immediately.",tenant);
 }
}

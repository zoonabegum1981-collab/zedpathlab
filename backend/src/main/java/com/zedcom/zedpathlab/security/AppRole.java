package com.zedcom.zedpathlab.security;
import jakarta.persistence.*;
import java.util.UUID;
@Entity @Table(name="app_role")
public class AppRole {
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
 @Column(name="tenant_id",nullable=false) private UUID tenantId;
 @Column(nullable=false) private String code;
 @Column(nullable=false) private String name;
 public UUID getId(){return id;} public UUID getTenantId(){return tenantId;} public String getCode(){return code;} public String getName(){return name;}
}
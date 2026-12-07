package com.zedcom.zedpathlab.security;
import jakarta.persistence.*;import java.util.*;
@Entity @Table(name="app_role")
public class AppRole {
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
 @Column(name="tenant_id",nullable=false) private UUID tenantId;
 @Column(nullable=false) private String code;
 @Column(nullable=false) private String name;
 @ManyToMany(fetch=FetchType.EAGER)
 @JoinTable(name="role_permission",joinColumns=@JoinColumn(name="role_id"),inverseJoinColumns=@JoinColumn(name="permission_id"))
 private Set<AppPermission> permissions=new HashSet<>();
 public UUID getId(){return id;}public UUID getTenantId(){return tenantId;}public String getCode(){return code;}public String getName(){return name;}public Set<AppPermission> getPermissions(){return permissions;}
}
package com.zedcom.zedpathlab.security;
import jakarta.persistence.*;
import java.util.*;
@Entity @Table(name="app_user")
public class AppUser {
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
 @Column(name="tenant_id",nullable=false) private UUID tenantId;
 @Column(nullable=false) private String email;
 @Column(name="password_hash",nullable=false) private String passwordHash;
 @Column(name="full_name",nullable=false) private String fullName;
 @Column(nullable=false) private boolean active;
 @Column(name="token_version",nullable=false) private int tokenVersion;
 @Column(name="mfa_required",nullable=false) private boolean mfaRequired;
 @Column(name="email_verified",nullable=false) private boolean emailVerified;
 @ManyToMany(fetch=FetchType.EAGER)
 @JoinTable(name="user_role",joinColumns=@JoinColumn(name="user_id"),inverseJoinColumns=@JoinColumn(name="role_id"))
 private Set<AppRole> roles=new HashSet<>();
 public UUID getId(){return id;} public UUID getTenantId(){return tenantId;} public String getEmail(){return email;} public String getPasswordHash(){return passwordHash;} public String getFullName(){return fullName;} public boolean isActive(){return active;} public int getTokenVersion(){return tokenVersion;} public boolean isMfaRequired(){return mfaRequired;} public boolean isEmailVerified(){return emailVerified;} public Set<AppRole> getRoles(){return roles;}
}
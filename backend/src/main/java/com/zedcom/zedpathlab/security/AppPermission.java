package com.zedcom.zedpathlab.security;
import jakarta.persistence.*;import java.util.UUID;
@Entity @Table(name="app_permission")
public class AppPermission {
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
 @Column(nullable=false,unique=true) private String code;
 @Column(nullable=false) private String description;
 public UUID getId(){return id;}public String getCode(){return code;}public String getDescription(){return description;}
}
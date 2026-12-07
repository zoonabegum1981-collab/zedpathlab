package com.zedcom.zedpathlab.catalogue;
import jakarta.persistence.*;import java.util.UUID;
@Entity @Table(name="test_catalogue",uniqueConstraints=@UniqueConstraint(columnNames={"tenant_id","test_code"}))
public class LabTest{
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
 @Column(name="tenant_id",nullable=false,updatable=false) private UUID tenantId;
 @Column(name="test_code",nullable=false) private String testCode;
 @Column(name="test_name",nullable=false) private String testName;
 @Column(name="specimen_type",nullable=false) private String specimenType;
 @Column(nullable=false) private boolean active=true;
 protected LabTest(){}
 public LabTest(UUID tenantId,String code,String name,String specimen){this.tenantId=tenantId;this.testCode=code;this.testName=name;this.specimenType=specimen;}
 public UUID getId(){return id;}public String getTestCode(){return testCode;}public String getTestName(){return testName;}public String getSpecimenType(){return specimenType;}public boolean isActive(){return active;}
}
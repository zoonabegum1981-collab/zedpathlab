package com.zedcom.zedpathlab.patient;
import jakarta.persistence.*;import java.time.*;import java.util.UUID;
@Entity @Table(name="patient",uniqueConstraints=@UniqueConstraint(columnNames={"tenant_id","patient_number"}))
public class Patient {
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
 @Column(name="tenant_id",nullable=false,updatable=false) private UUID tenantId;
 @Column(name="patient_number",nullable=false) private String patientNumber;
 @Column(name="full_name",nullable=false) private String fullName;
 @Column(name="date_of_birth") private LocalDate dateOfBirth;
 @Column(name="sex_at_birth") private String sexAtBirth;
 @Column(name="phone_e164") private String phoneE164;
 @Column private String email;
 @Column(name="sms_consent",nullable=false) private boolean smsConsent;
 @Column(name="sms_consent_at") private Instant smsConsentAt;
 @Column(name="created_at",nullable=false,updatable=false) private Instant createdAt;
 protected Patient(){}
 public Patient(UUID tenantId,String patientNumber,String fullName,LocalDate dob,String sex,String phone,String email,boolean smsConsent){this.tenantId=tenantId;this.patientNumber=patientNumber;this.fullName=fullName;this.dateOfBirth=dob;this.sexAtBirth=sex;this.phoneE164=phone;this.email=email;this.createdAt=Instant.now();updateSmsConsent(smsConsent);}
 public void updateSmsConsent(boolean consent){this.smsConsent=consent;this.smsConsentAt=consent?Instant.now():null;}
 public UUID getId(){return id;}public String getPatientNumber(){return patientNumber;}public String getFullName(){return fullName;}public LocalDate getDateOfBirth(){return dateOfBirth;}public String getSexAtBirth(){return sexAtBirth;}public String getPhoneE164(){return phoneE164;}public String getEmail(){return email;}public boolean isSmsConsent(){return smsConsent;}public Instant getSmsConsentAt(){return smsConsentAt;}public Instant getCreatedAt(){return createdAt;}
}
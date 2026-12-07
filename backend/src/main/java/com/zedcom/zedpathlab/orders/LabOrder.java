package com.zedcom.zedpathlab.orders;
import jakarta.persistence.*;import java.time.Instant;import java.util.UUID;
@Entity @Table(name="lab_order",uniqueConstraints=@UniqueConstraint(columnNames={"tenant_id","order_number"}))
public class LabOrder{
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
 @Column(name="tenant_id",nullable=false,updatable=false) private UUID tenantId;
 @Column(name="patient_id",nullable=false) private UUID patientId;
 @Column(name="order_number",nullable=false) private String orderNumber;
 @Column(nullable=false) private String status="BOOKED";
 @Column(name="ordered_at",nullable=false) private Instant orderedAt=Instant.now();
 @Column(name="created_by") private UUID createdBy;
 protected LabOrder(){}
 public LabOrder(UUID tenant,UUID patient,String number,UUID actor){tenantId=tenant;patientId=patient;orderNumber=number;createdBy=actor;}
 public void setStatus(String value){status=value;}
 public UUID getId(){return id;}public UUID getPatientId(){return patientId;}public String getOrderNumber(){return orderNumber;}public String getStatus(){return status;}public Instant getOrderedAt(){return orderedAt;}
}
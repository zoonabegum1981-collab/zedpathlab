package com.zedcom.zedpathlab.specimen;
import jakarta.persistence.*;import java.time.Instant;import java.util.UUID;
@Entity @Table(name="specimen",uniqueConstraints=@UniqueConstraint(columnNames={"tenant_id","accession_number"}))
public class Specimen{
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
 @Column(name="tenant_id",nullable=false,updatable=false) private UUID tenantId;
 @Column(name="order_item_id",nullable=false) private UUID orderItemId;
 @Column(name="accession_number",nullable=false) private String accessionNumber;
 @Column(name="specimen_type",nullable=false) private String specimenType;
 @Column(name="collected_at") private Instant collectedAt;
 @Column(name="received_at") private Instant receivedAt;
 @Column(nullable=false) private String status="COLLECTED";
 protected Specimen(){}
 public Specimen(UUID tenant,UUID item,String accession,String type){tenantId=tenant;orderItemId=item;accessionNumber=accession;specimenType=type;collectedAt=Instant.now();}
 public void receive(){if(!"COLLECTED".equals(status))throw new IllegalStateException("Only collected specimens can be received");status="RECEIVED";receivedAt=Instant.now();}
 public UUID getId(){return id;}public UUID getOrderItemId(){return orderItemId;}public String getAccessionNumber(){return accessionNumber;}public String getSpecimenType(){return specimenType;}public Instant getCollectedAt(){return collectedAt;}public Instant getReceivedAt(){return receivedAt;}public String getStatus(){return status;}
}
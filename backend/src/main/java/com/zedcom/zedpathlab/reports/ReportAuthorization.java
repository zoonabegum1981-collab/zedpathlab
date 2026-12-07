package com.zedcom.zedpathlab.reports;
import jakarta.persistence.*;import java.time.Instant;import java.util.UUID;
@Entity @Table(name="report_authorization",uniqueConstraints=@UniqueConstraint(columnNames={"order_id","report_version"}))
public class ReportAuthorization{
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
 @Column(name="order_id",nullable=false) private UUID orderId;
 @Column(name="authorized_by",nullable=false) private UUID authorizedBy;
 @Column(name="authorized_at",nullable=false) private Instant authorizedAt=Instant.now();
 @Column(name="report_version",nullable=false) private int reportVersion=1;
 protected ReportAuthorization(){}
 public ReportAuthorization(UUID orderId,UUID actor,int version){this.orderId=orderId;authorizedBy=actor;reportVersion=version;}
 public UUID getId(){return id;}public UUID getOrderId(){return orderId;}public UUID getAuthorizedBy(){return authorizedBy;}public Instant getAuthorizedAt(){return authorizedAt;}public int getReportVersion(){return reportVersion;}
}
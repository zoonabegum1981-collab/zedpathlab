package com.zedcom.zedpathlab.orders;
import jakarta.persistence.*;import java.util.UUID;
@Entity @Table(name="lab_order_item")
public class LabOrderItem{
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
 @Column(name="order_id",nullable=false) private UUID orderId;
 @Column(name="test_id",nullable=false) private UUID testId;
 @Column(nullable=false) private String status="PENDING";
 protected LabOrderItem(){}
 public LabOrderItem(UUID orderId,UUID testId){this.orderId=orderId;this.testId=testId;}
 public void setStatus(String value){status=value;}
 public UUID getId(){return id;}public UUID getOrderId(){return orderId;}public UUID getTestId(){return testId;}public String getStatus(){return status;}
}
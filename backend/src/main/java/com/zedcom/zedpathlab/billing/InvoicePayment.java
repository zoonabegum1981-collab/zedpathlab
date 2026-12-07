package com.zedcom.zedpathlab.billing;
import jakarta.persistence.*;import java.math.BigDecimal;import java.time.Instant;import java.util.UUID;
@Entity @Table(name="invoice_payment")
public class InvoicePayment{
 @Id private UUID id;@Column(name="invoice_id",nullable=false) private UUID invoiceId;@Column(nullable=false,precision=14,scale=2) private BigDecimal amount;@Column(nullable=false) private String method;private String reference;@Column(nullable=false) private String status="RECORDED";@Column(name="received_at",nullable=false) private Instant receivedAt=Instant.now();@Column(name="received_by") private UUID receivedBy;
 protected InvoicePayment(){}
 public InvoicePayment(UUID id,UUID invoice,BigDecimal amount,String method,String reference,UUID actor){this.id=id;invoiceId=invoice;this.amount=amount;this.method=method;this.reference=reference;receivedBy=actor;}
 public UUID getId(){return id;}public BigDecimal getAmount(){return amount;}public String getMethod(){return method;}public String getReference(){return reference;}public Instant getReceivedAt(){return receivedAt;}
}
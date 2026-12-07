package com.zedcom.zedpathlab.billing;
import jakarta.persistence.*;import java.math.BigDecimal;import java.util.UUID;
@Entity @Table(name="invoice_line")
public class InvoiceLine{
 @Id private UUID id;@Column(name="invoice_id",nullable=false) private UUID invoiceId;@Column(nullable=false) private String description;@Column(nullable=false,precision=12,scale=3) private BigDecimal quantity;@Column(name="unit_price",nullable=false,precision=14,scale=2) private BigDecimal unitPrice;@Column(name="line_total",nullable=false,precision=14,scale=2) private BigDecimal lineTotal;
 protected InvoiceLine(){}
 public InvoiceLine(UUID id,UUID invoice,String description,BigDecimal quantity,BigDecimal unitPrice,BigDecimal total){this.id=id;invoiceId=invoice;this.description=description;this.quantity=quantity;this.unitPrice=unitPrice;lineTotal=total;}
 public UUID getId(){return id;}public String getDescription(){return description;}public BigDecimal getQuantity(){return quantity;}public BigDecimal getUnitPrice(){return unitPrice;}public BigDecimal getLineTotal(){return lineTotal;}
}
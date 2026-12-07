package com.zedcom.zedpathlab.billing;

import com.zedcom.zedpathlab.audit.AuditService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/billing/invoices")
public class BillingController {
  private final JdbcTemplate jdbc;
  private final AuditService audit;
  public BillingController(JdbcTemplate jdbc, AuditService audit) { this.jdbc=jdbc; this.audit=audit; }

  public record ItemRequest(@NotBlank @Size(max=180) String description,
      @NotNull @DecimalMin("0.01") @Digits(integer=8,fraction=2) BigDecimal quantity,
      @NotNull @DecimalMin("0.00") @Digits(integer=12,fraction=2) BigDecimal unitPrice) {}
  public record CreateInvoiceRequest(@NotNull UUID patientId, UUID orderId,
      @NotBlank @Size(max=50) String invoiceNumber,
      @Pattern(regexp="[A-Z]{3}") String currency,
      @NotNull @DecimalMin("0.00") @DecimalMax("100.00") @Digits(integer=3,fraction=2) BigDecimal taxRate,
      @NotEmpty @Size(max=50) List<@Valid ItemRequest> items) {}
  public record PaymentRequest(@NotNull @DecimalMin("0.01") @Digits(integer=12,fraction=2) BigDecimal amount,
      @Pattern(regexp="CASH|CARD|BANK_TRANSFER|UPI|OTHER") String method,
      @Size(max=100) String reference) {}
  public record InvoiceItemView(UUID id,String description,BigDecimal quantity,BigDecimal unitPrice,BigDecimal lineTotal) {}
  public record InvoiceView(UUID id,String invoiceNumber,UUID patientId,UUID orderId,String status,String currency,
      BigDecimal subtotal,BigDecimal taxAmount,BigDecimal totalAmount,BigDecimal paidAmount,
      Instant createdAt,Instant issuedAt,List<InvoiceItemView> items) {}
  public record PaymentView(UUID id,BigDecimal amount,String currency,String method,String reference,Instant receivedAt) {}

  private InvoiceView view(UUID tenant, UUID id) {
    Map<String,Object> row=jdbc.queryForMap("select i.*, coalesce((select sum(p.amount) from invoice_payment p where p.invoice_id=i.id and p.tenant_id=i.tenant_id),0) paid_amount from invoice i where i.id=? and i.tenant_id=?",id,tenant);
    List<InvoiceItemView> items=jdbc.query("select id,description,quantity,unit_price,line_total from invoice_item where invoice_id=? order by id",(rs,n)->new InvoiceItemView((UUID)rs.getObject("id"),rs.getString("description"),rs.getBigDecimal("quantity"),rs.getBigDecimal("unit_price"),rs.getBigDecimal("line_total")),id);
    return new InvoiceView((UUID)row.get("id"),(String)row.get("invoice_number"),(UUID)row.get("patient_id"),(UUID)row.get("order_id"),(String)row.get("status"),((String)row.get("currency")).trim(),(BigDecimal)row.get("subtotal"),(BigDecimal)row.get("tax_amount"),(BigDecimal)row.get("total_amount"),(BigDecimal)row.get("paid_amount"),toInstant(row.get("created_at")),toInstant(row.get("issued_at")),items);
  }

  @GetMapping @PreAuthorize("hasAuthority('BILLING_READ')")
  public List<InvoiceView> list(@AuthenticationPrincipal Jwt jwt) {
    UUID tenant=tenant(jwt);
    return jdbc.query("select id from invoice where tenant_id=? order by created_at desc limit 250",(rs,n)->(UUID)rs.getObject(1),tenant).stream().map(id->view(tenant,id)).toList();
  }

  @PostMapping @Transactional @PreAuthorize("hasAuthority('BILLING_MANAGE')")
  public ResponseEntity<?> create(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody CreateInvoiceRequest request) {
    UUID tenant=tenant(jwt),actor=actor(jwt);
    if(jdbc.queryForObject("select count(*) from patient where id=? and tenant_id=?",Integer.class,request.patientId(),tenant)==0)
      return ResponseEntity.badRequest().body(Map.of("error","Patient not found in this laboratory"));
    if(request.orderId()!=null && jdbc.queryForObject("select count(*) from lab_order where id=? and tenant_id=? and patient_id=?",Integer.class,request.orderId(),tenant,request.patientId())==0)
      return ResponseEntity.badRequest().body(Map.of("error","Order does not belong to this patient and laboratory"));
    if(jdbc.queryForObject("select count(*) from invoice where tenant_id=? and invoice_number=?",Integer.class,tenant,request.invoiceNumber().trim())>0)
      return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error","Invoice number already exists"));
    BigDecimal subtotal=BigDecimal.ZERO;
    List<BigDecimal> lineTotals=new ArrayList<>();
    for(ItemRequest item:request.items()) { BigDecimal line=item.quantity().multiply(item.unitPrice()).setScale(2,RoundingMode.HALF_UP);lineTotals.add(line);subtotal=subtotal.add(line); }
    subtotal=subtotal.setScale(2,RoundingMode.HALF_UP);
    BigDecimal tax=subtotal.multiply(request.taxRate()).divide(new BigDecimal("100"),2,RoundingMode.HALF_UP);
    BigDecimal total=subtotal.add(tax).setScale(2,RoundingMode.HALF_UP);
    UUID id=UUID.randomUUID();String currency=request.currency()==null?"INR":request.currency();
    jdbc.update("insert into invoice(id,tenant_id,patient_id,order_id,invoice_number,status,currency,subtotal,tax_amount,total_amount,created_by) values(?,?,?,?,?,'DRAFT',?,?,?,?,?)",
      id,tenant,request.patientId(),request.orderId(),request.invoiceNumber().trim(),currency,subtotal,tax,total,actor);
    for(int i=0;i<request.items().size();i++){ItemRequest item=request.items().get(i);jdbc.update("insert into invoice_item(id,invoice_id,description,quantity,unit_price,line_total) values(?,?,?,?,?,?)",UUID.randomUUID(),id,item.description().trim(),item.quantity(),item.unitPrice(),lineTotals.get(i));}
    audit.record(tenant,actor,"INVOICE_CREATED","INVOICE",id);
    return ResponseEntity.status(HttpStatus.CREATED).body(view(tenant,id));
  }

  @GetMapping("/{id}") @PreAuthorize("hasAuthority('BILLING_READ')")
  public ResponseEntity<InvoiceView> get(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id) {
    UUID tenant=tenant(jwt);
    if(jdbc.queryForObject("select count(*) from invoice where id=? and tenant_id=?",Integer.class,id,tenant)==0)return ResponseEntity.notFound().build();
    return ResponseEntity.ok(view(tenant,id));
  }

  @PostMapping("/{id}/issue") @Transactional @PreAuthorize("hasAuthority('BILLING_MANAGE')")
  public ResponseEntity<?> issue(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id) {
    UUID tenant=tenant(jwt),actor=actor(jwt);
    int changed=jdbc.update("update invoice set status='ISSUED',issued_at=now() where id=? and tenant_id=? and status='DRAFT'",id,tenant);
    if(changed==0)return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error","Only a draft invoice can be issued"));
    audit.record(tenant,actor,"INVOICE_ISSUED","INVOICE",id);
    return ResponseEntity.ok(view(tenant,id));
  }

  @PostMapping("/{id}/payments") @Transactional @PreAuthorize("hasAuthority('BILLING_MANAGE')")
  public ResponseEntity<?> payment(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id,@Valid @RequestBody PaymentRequest request) {
    UUID tenant=tenant(jwt),actor=actor(jwt);
    Map<String,Object> invoice;
    try{invoice=jdbc.queryForMap("select * from invoice where id=? and tenant_id=? for update",id,tenant);}
    catch(org.springframework.dao.EmptyResultDataAccessException e){return ResponseEntity.notFound().build();}
    String status=(String)invoice.get("status");
    if(!Set.of("ISSUED","PARTIALLY_PAID").contains(status))return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error","Payments can only be recorded against issued invoices"));
    BigDecimal paid=jdbc.queryForObject("select coalesce(sum(amount),0) from invoice_payment where invoice_id=? and tenant_id=?",BigDecimal.class,id,tenant);
    BigDecimal total=(BigDecimal)invoice.get("total_amount");BigDecimal amount=request.amount().setScale(2,RoundingMode.HALF_UP);
    if(amount.compareTo(total.subtract(paid))>0)return ResponseEntity.badRequest().body(Map.of("error","Payment exceeds the outstanding balance"));
    UUID paymentId=UUID.randomUUID();
    jdbc.update("insert into invoice_payment(id,tenant_id,invoice_id,amount,currency,method,reference,received_by) values(?,?,?,?,?,?,?,?)",paymentId,tenant,id,amount,invoice.get("currency"),request.method()==null?"OTHER":request.method(),request.reference(),actor);
    BigDecimal newPaid=paid.add(amount);
    jdbc.update("update invoice set status=? where id=? and tenant_id=?",newPaid.compareTo(total)>=0?"PAID":"PARTIALLY_PAID",id,tenant);
    audit.record(tenant,actor,"PAYMENT_RECORDED","INVOICE_PAYMENT",paymentId);
    return ResponseEntity.status(HttpStatus.CREATED).body(view(tenant,id));
  }

  @GetMapping("/{id}/payments") @PreAuthorize("hasAuthority('BILLING_READ')")
  public ResponseEntity<?> payments(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id) {
    UUID tenant=tenant(jwt);
    if(jdbc.queryForObject("select count(*) from invoice where id=? and tenant_id=?",Integer.class,id,tenant)==0)return ResponseEntity.notFound().build();
    return ResponseEntity.ok(jdbc.query("select id,amount,currency,method,reference,received_at from invoice_payment where invoice_id=? and tenant_id=? order by received_at desc",(rs,n)->new PaymentView((UUID)rs.getObject("id"),rs.getBigDecimal("amount"),rs.getString("currency").trim(),rs.getString("method"),rs.getString("reference"),rs.getTimestamp("received_at").toInstant()),id,tenant));
  }
  private Instant toInstant(Object value) {
    if (value == null) return null;
    if (value instanceof java.sql.Timestamp timestamp) return timestamp.toInstant();
    if (value instanceof java.time.OffsetDateTime offset) return offset.toInstant();
    if (value instanceof Instant instant) return instant;
    throw new IllegalStateException("Unsupported timestamp type from database");
  }
  private UUID tenant(Jwt jwt){return UUID.fromString(jwt.getClaimAsString("tenant_id"));}
  private UUID actor(Jwt jwt){return UUID.fromString(jwt.getSubject());}
}

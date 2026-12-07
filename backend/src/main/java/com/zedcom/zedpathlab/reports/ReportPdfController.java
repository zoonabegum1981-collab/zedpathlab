package com.zedcom.zedpathlab.reports;
import com.zedcom.zedpathlab.audit.AuditService;import com.zedcom.zedpathlab.orders.*;import java.util.UUID;
import org.springframework.http.*;import org.springframework.security.access.prepost.PreAuthorize;import org.springframework.security.core.annotation.AuthenticationPrincipal;import org.springframework.security.oauth2.jwt.Jwt;import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/orders")
public class ReportPdfController{
 private final LabOrderRepository orders;private final ReportAuthorizationRepository authorizations;private final ReportPdfService pdf;private final AuditService audit;
 public ReportPdfController(LabOrderRepository o,ReportAuthorizationRepository a,ReportPdfService p,AuditService audit){orders=o;authorizations=a;pdf=p;this.audit=audit;}
 @GetMapping(value="/{orderId}/report.pdf",produces=MediaType.APPLICATION_PDF_VALUE) @PreAuthorize("hasAuthority('RESULT_READ')")
 public ResponseEntity<byte[]> download(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID orderId){UUID tenant=UUID.fromString(jwt.getClaimAsString("tenant_id"));UUID actor=UUID.fromString(jwt.getSubject());LabOrder order=orders.findByIdAndTenantId(orderId,tenant).orElse(null);if(order==null)return ResponseEntity.notFound().build();if(!"AUTHORIZED".equals(order.getStatus())||authorizations.findAllByOrderIdOrderByReportVersionDesc(orderId).isEmpty())return ResponseEntity.status(HttpStatus.CONFLICT).build();byte[] bytes=pdf.generate(tenant,orderId);audit.record(tenant,actor,"REPORT_DOWNLOADED","LAB_ORDER",orderId);return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF).header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=ZedPathLab-"+order.getOrderNumber()+".pdf").header(HttpHeaders.CACHE_CONTROL,"no-store").body(bytes);}
}

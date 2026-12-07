package com.zedcom.zedpathlab.reports;
import com.zedcom.zedpathlab.audit.AuditService;import java.util.UUID;import org.springframework.http.*;import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/public/reports")
public class PublicReportAccessController{
 private final ReportAccessService access;private final ReportPdfService pdf;private final AuditService audit;
 public PublicReportAccessController(ReportAccessService a,ReportPdfService p,AuditService audit){access=a;pdf=p;this.audit=audit;}
 @GetMapping(value="/access",produces=MediaType.APPLICATION_PDF_VALUE)
 public ResponseEntity<byte[]> access(@RequestParam String token){var grant=access.consume(token);if(grant.isEmpty())return ResponseEntity.notFound().build();var g=grant.get();byte[] document=pdf.generate(g.tenantId(),g.orderId());audit.record(g.tenantId(),null,"REPORT_LINK_ACCESSED","LAB_ORDER",g.orderId());return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF).header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=ZedPathLab-report.pdf").header(HttpHeaders.CACHE_CONTROL,"no-store").body(document);}
}

package com.zedcom.zedpathlab.notifications;
import com.zedcom.zedpathlab.patient.*;import com.zedcom.zedpathlab.reports.ReportAccessService;import java.time.Instant;import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;import org.springframework.jdbc.core.JdbcTemplate;import org.springframework.stereotype.Service;import org.springframework.transaction.event.TransactionalEventListener;import org.springframework.transaction.event.TransactionPhase;
@Service
public class SmsNotificationService{
 private final PatientRepository patients;private final SmsGateway gateway;private final JdbcTemplate jdbc;private final ReportAccessService reportAccess;private final String publicBaseUrl;
 public SmsNotificationService(PatientRepository p,SmsGateway g,JdbcTemplate j,ReportAccessService reportAccess,@Value("${PUBLIC_REPORT_BASE_URL:}") String publicBaseUrl){patients=p;gateway=g;jdbc=j;this.reportAccess=reportAccess;this.publicBaseUrl=publicBaseUrl;}
 @TransactionalEventListener(phase=TransactionPhase.AFTER_COMMIT)
 public void onStatus(SmsStatusEvent event){
  Patient patient=patients.findByIdAndTenantId(event.patientId(),event.tenantId()).orElse(null);if(patient==null)return;
  String body=switch(event.eventType()){case "SAMPLE_COLLECTED"->"Your laboratory sample has been collected. Please retain your accession reference.";case "REPORT_READY"->null;default->null;};
  String status="SKIPPED",providerId=null,failure=null,destination=patient.getPhoneE164();
  if(!patient.isSmsConsent())failure="CONSENT_NOT_GRANTED";
  else if(destination==null||destination.isBlank())failure="PHONE_NOT_AVAILABLE";
  else if(!gateway.isConfigured())failure="PROVIDER_NOT_CONFIGURED";
  else if("REPORT_READY".equals(event.eventType())&&(event.orderId()==null||publicBaseUrl.isBlank()))failure="SECURE_REPORT_URL_NOT_CONFIGURED";
  else try{
   if("REPORT_READY".equals(event.eventType())){String token=reportAccess.issue(event.tenantId(),event.patientId(),event.orderId());String base=publicBaseUrl.replaceAll("/+$","");body="Your laboratory report is ready. Access it once within 15 minutes using this secure link: "+base+"/api/public/reports/access?token="+token;}
   if(body==null)failure="UNSUPPORTED_NOTIFICATION";
   else{providerId=gateway.send(destination,body);status="SENT";}
  }catch(Exception e){status="FAILED";failure="PROVIDER_SEND_FAILED";}
  if(body==null)body="Notification content unavailable";
  jdbc.update("insert into sms_outbox(id,tenant_id,patient_id,event_type,destination,message_body,status,provider_message_id,sent_at,failure_code) values(?,?,?,?,?,?,?,?,?,?)",UUID.randomUUID(),event.tenantId(),event.patientId(),event.eventType(),destination,body,status,providerId,"SENT".equals(status)?Instant.now():null,failure);
 }
}

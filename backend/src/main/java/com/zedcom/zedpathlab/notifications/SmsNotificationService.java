package com.zedcom.zedpathlab.notifications;
import com.zedcom.zedpathlab.patient.*;import java.time.Instant;import java.util.UUID;import org.springframework.jdbc.core.JdbcTemplate;import org.springframework.stereotype.Service;import org.springframework.transaction.event.TransactionalEventListener;import org.springframework.transaction.event.TransactionPhase;
@Service
public class SmsNotificationService{
 private final PatientRepository patients;private final SmsGateway gateway;private final JdbcTemplate jdbc;
 public SmsNotificationService(PatientRepository p,SmsGateway g,JdbcTemplate j){patients=p;gateway=g;jdbc=j;}
 @TransactionalEventListener(phase=TransactionPhase.AFTER_COMMIT)
 public void onStatus(SmsStatusEvent event){
  Patient patient=patients.findByIdAndTenantId(event.patientId(),event.tenantId()).orElse(null);String body=switch(event.eventType()){case "SAMPLE_COLLECTED"->"Your laboratory sample has been collected. Please retain your accession reference.";case "REPORT_READY"->"Your laboratory report is ready. Please sign in to your secure laboratory portal or contact your laboratory.";default->null;};
  if(patient==null||body==null)return;String status="SKIPPED",providerId=null,failure=null;String destination=patient.getPhoneE164();
  if(!patient.isSmsConsent())failure="CONSENT_NOT_GRANTED";else if(destination==null||destination.isBlank())failure="PHONE_NOT_AVAILABLE";else if(!gateway.isConfigured())failure="PROVIDER_NOT_CONFIGURED";else try{providerId=gateway.send(destination,body);status="SENT";}catch(Exception e){status="FAILED";failure="PROVIDER_SEND_FAILED";}
  jdbc.update("insert into sms_outbox(id,tenant_id,patient_id,event_type,destination,message_body,status,provider_message_id,sent_at,failure_code) values(?,?,?,?,?,?,?,?,?,?)",UUID.randomUUID(),event.tenantId(),event.patientId(),event.eventType(),destination,body,status,providerId,"SENT".equals(status)?Instant.now():null,failure);
 }
}
package com.zedcom.zedpathlab.notifications;
import java.util.UUID;
public record SmsStatusEvent(UUID tenantId,UUID patientId,String eventType){}

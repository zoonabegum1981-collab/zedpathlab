package com.zedcom.zedpathlab.notifications;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;import org.springframework.stereotype.Component;
@Component @ConditionalOnMissingBean(SmsGateway.class)
public class DisabledSmsGateway implements SmsGateway{public boolean isConfigured(){return false;}public String send(String destination,String message){throw new IllegalStateException("SMS provider is not configured");}}
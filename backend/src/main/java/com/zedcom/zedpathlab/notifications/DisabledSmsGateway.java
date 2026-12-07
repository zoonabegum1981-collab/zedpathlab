package com.zedcom.zedpathlab.notifications;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;import org.springframework.stereotype.Component;
@Component @ConditionalOnProperty(prefix="zedpathlab.sms",name="provider",havingValue="disabled",matchIfMissing=true)
public class DisabledSmsGateway implements SmsGateway{public boolean isConfigured(){return false;}public String send(String destination,String message){throw new IllegalStateException("SMS provider is not configured");}}

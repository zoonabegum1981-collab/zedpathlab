package com.zedcom.zedpathlab.notifications;
import org.springframework.beans.factory.annotation.Value;import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;import org.springframework.http.MediaType;import org.springframework.stereotype.Component;import org.springframework.util.LinkedMultiValueMap;import org.springframework.util.MultiValueMap;import org.springframework.web.client.RestClient;import java.util.Map;
@Component @ConditionalOnProperty(prefix="zedpathlab.sms",name="provider",havingValue="twilio")
public class TwilioSmsGateway implements SmsGateway{
 private final String sid,token,from;private final RestClient client=RestClient.create();
 public TwilioSmsGateway(@Value("${TWILIO_ACCOUNT_SID:}") String sid,@Value("${TWILIO_AUTH_TOKEN:}") String token,@Value("${TWILIO_FROM_NUMBER:}") String from){this.sid=sid;this.token=token;this.from=from;}
 public boolean isConfigured(){return !sid.isBlank()&&!token.isBlank()&&!from.isBlank();}
 public String send(String destination,String message){if(!isConfigured())throw new IllegalStateException("Twilio credentials are incomplete");MultiValueMap<String,String> form=new LinkedMultiValueMap<>();form.add("To",destination);form.add("From",from);form.add("Body",message);Map<?,?> response=client.post().uri("https://api.twilio.com/2010-04-01/Accounts/{sid}/Messages.json",sid).headers(h->h.setBasicAuth(sid,token)).contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).retrieve().body(Map.class);Object id=response==null?null:response.get("sid");return id==null?"":id.toString();}
}
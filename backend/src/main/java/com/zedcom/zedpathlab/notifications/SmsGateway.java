package com.zedcom.zedpathlab.notifications;
public interface SmsGateway{boolean isConfigured();String send(String destination,String message);}
package com.raghav.monitor.alert;

public interface EmailService {
    void sendAlert(String to, String subject, String body);
}

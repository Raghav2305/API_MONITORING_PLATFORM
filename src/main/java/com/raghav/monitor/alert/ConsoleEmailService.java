package com.raghav.monitor.alert;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

@Service
@Profile("!prod")
@Slf4j
public class ConsoleEmailService implements EmailService {

    @Override
    public void sendAlert(String to, String subject, String body) {
        log.info("[EMAIL STUB] To: {} | Subject: {} | Body: {}", to, subject, body);
    }
}

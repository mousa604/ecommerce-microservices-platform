package com.mousamart.notificationservice.provider;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class MockEmailProvider implements EmailProvider {

    private static final Logger log =
            LoggerFactory.getLogger(MockEmailProvider.class);

    @Override
    public void send(
            String recipient,
            String subject,
            String body
    ) {

        log.info("========== MOCK EMAIL ==========");
        log.info("To: {}", recipient);
        log.info("Subject: {}", subject);
        log.info("Body: {}", body);
        log.info("================================");
    }
}
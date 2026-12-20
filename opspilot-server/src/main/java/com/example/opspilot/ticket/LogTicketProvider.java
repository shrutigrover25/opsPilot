package com.example.opspilot.ticket;

import java.util.UUID;

import org.springframework.stereotype.Component;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;

@Component
@ConditionalOnMissingBean(TicketProvider.class)
public class LogTicketProvider implements TicketProvider {

    @Override
    public String providerName() {
        return "local-log";
    }

    @Override
    public String create(String title, String description) {
        org.slf4j.LoggerFactory.getLogger(LogTicketProvider.class)
                .info("Ticket requested: {} - {}", title, description);
        return "LOCAL-" + UUID.randomUUID().toString().substring(0, 8);
    }
}

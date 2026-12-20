package com.example.opspilot.alert;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Always on: writes alerts to the server log, handy in local development.
 */
@Component
public class LogNotifier implements Notifier {

    private static final Logger log = LoggerFactory.getLogger("copilot.alerts");

    @Override
    public String name() {
        return "log";
    }

    @Override
    public boolean isConfigured() {
        return true;
    }

    @Override
    public void send(Alert alert) {
        log.warn("{} | {} | {}", alert.headline(), alert.culprit(),
                alert.summary() == null ? "no analysis" : alert.summary());
    }
}

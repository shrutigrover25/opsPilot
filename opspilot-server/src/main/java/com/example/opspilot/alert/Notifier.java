package com.example.opspilot.alert;

public interface Notifier {

    String name();

    boolean isConfigured();

    void send(Alert alert);
}

package com.example.opspilot.ticket;

public interface TicketProvider {
    String providerName();

    String create(String title, String description);
}

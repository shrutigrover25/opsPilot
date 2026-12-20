package com.example.opspilot.ticket;

import java.sql.Timestamp;
import java.time.Instant;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class TicketService {

    private final JdbcTemplate jdbc;
    private final TicketProvider provider;

    public TicketService(JdbcTemplate jdbc, TicketProvider provider) {
        this.jdbc = jdbc;
        this.provider = provider;
    }

    public int create(Long incidentId, String title, String description) {
        String externalId = provider.create(title, description);
        return jdbc.update("""
                insert into ticket(incident_id, external_id, title, description, provider, status, created_at)
                values (?, ?, ?, ?, ?, 'OPEN', ?)
                """, incidentId, externalId, title, description, provider.providerName(), Timestamp.from(Instant.now()));
    }
}

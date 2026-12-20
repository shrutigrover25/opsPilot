package com.example.opspilot.approval;

import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.Instant;

import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.example.opspilot.ticket.TicketService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@Service
public class ApprovalService {

    private final JdbcTemplate jdbc;
    private final TicketService tickets;
    private final ObjectMapper objectMapper;

    public ApprovalService(JdbcTemplate jdbc, TicketService tickets, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.tickets = tickets;
        this.objectMapper = objectMapper;
    }

    public ApprovalController.ActionResponse request(ApprovalController.ActionRequest request) {
        if (request.actionType() == null || request.actionType().isBlank()) {
            throw new IllegalArgumentException("actionType is required");
        }
        Instant now = Instant.now();
        KeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement("""
                    insert into agent_action(incident_id, action_type, status, payload, requested_by, requested_at)
                    values (?, ?, 'PENDING_APPROVAL', ?, ?, ?)
                    """, new String[]{"id"});
            if (request.incidentId() == null) {
                ps.setObject(1, null);
            } else {
                ps.setLong(1, request.incidentId());
            }
            ps.setString(2, request.actionType());
            ps.setString(3, request.payload());
            ps.setString(4, request.requestedBy());
            ps.setTimestamp(5, Timestamp.from(now));
            return ps;
        }, keys);
        long id = ((Number) keys.getKey()).longValue();
        return new ApprovalController.ActionResponse(id, "PENDING_APPROVAL", null);
    }

    public ApprovalController.ActionResponse approve(long id) {
        ensureStatus(id, "PENDING_APPROVAL");
        Action action = load(id);
        String result = execute(action);
        jdbc.update("update agent_action set status = 'APPROVED', result = ?, resolved_at = ? where id = ?",
                result, Timestamp.from(Instant.now()), id);
        return new ApprovalController.ActionResponse(id, "APPROVED", result);
    }

    public ApprovalController.ActionResponse reject(long id) {
        ensureStatus(id, "PENDING_APPROVAL");
        jdbc.update("update agent_action set status = 'REJECTED', resolved_at = ? where id = ?",
                Timestamp.from(Instant.now()), id);
        return new ApprovalController.ActionResponse(id, "REJECTED", null);
    }

    private String execute(Action action) {
        if ("CREATE_TICKET".equalsIgnoreCase(action.actionType())) {
            try {
                JsonNode payload = objectMapper.readTree(action.payload());
                tickets.create(action.incidentId(),
                        payload.path("title").asText("Incident " + action.incidentId()),
                        payload.path("description").asText());
                return "ticket created";
            } catch (Exception e) {
                throw new IllegalArgumentException("invalid CREATE_TICKET payload", e);
            }
        }
        throw new IllegalArgumentException("unsupported action type: " + action.actionType());
    }

    private void ensureStatus(long id, String expected) {
        String status = jdbc.queryForObject("select status from agent_action where id = ?", String.class, id);
        if (!expected.equals(status)) {
            throw new IllegalStateException("action " + id + " is " + status);
        }
    }

    private Action load(long id) {
        return jdbc.queryForObject("""
                select incident_id, action_type, payload from agent_action where id = ?
                """, (rs, rowNum) -> new Action(
                        rs.getObject("incident_id") == null ? null : rs.getLong("incident_id"),
                        rs.getString("action_type"), rs.getString("payload")), id);
    }

    private record Action(Long incidentId, String actionType, String payload) {}
}

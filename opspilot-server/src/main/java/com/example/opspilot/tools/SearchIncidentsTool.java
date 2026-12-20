package com.example.opspilot.tools;

import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class SearchIncidentsTool implements OpsPilotTool {

    private final JdbcTemplate jdbc;

    public SearchIncidentsTool(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public String name() {
        return "search_incidents";
    }

    @Override
    public String description() {
        return "Search incidents by service or exception text.";
    }

    @Override
    public Object execute(Map<String, Object> arguments) {
        String service = String.valueOf(arguments.getOrDefault("service", ""));
        String query = String.valueOf(arguments.getOrDefault("query", ""));
        return jdbc.query("""
                select id, service, exception_type, message_pattern, status
                from incident
                where (? = '' or service ilike '%' || ? || '%')
                  and (? = '' or exception_type ilike '%' || ? || '%' or coalesce(message_pattern, '') ilike '%' || ? || '%')
                order by last_seen desc limit 20
                """, (rs, rowNum) -> Map.of(
                        "id", rs.getLong("id"),
                        "service", rs.getString("service"),
                        "exceptionType", rs.getString("exception_type"),
                        "status", rs.getString("status"),
                        "message", rs.getString("message_pattern") == null ? "" : rs.getString("message_pattern")),
                service, service, query, query, query);
    }
}

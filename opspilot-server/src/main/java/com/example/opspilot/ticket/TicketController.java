package com.example.opspilot.ticket;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/tickets")
public class TicketController {

    private final TicketService service;

    public TicketController(TicketService service) {
        this.service = service;
    }

    @PostMapping
    public CreatedTicket create(@RequestBody TicketRequest request) {
        service.create(request.incidentId(), request.title(), request.description());
        return new CreatedTicket(request.title(), "created");
    }

    public record TicketRequest(Long incidentId, String title, String description) {}

    public record CreatedTicket(String title, String status) {}
}

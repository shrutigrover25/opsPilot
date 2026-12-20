package com.example.opspilot.approval;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/actions")
public class ApprovalController {

    private final ApprovalService service;

    public ApprovalController(ApprovalService service) {
        this.service = service;
    }

    @PostMapping("/request")
    public ActionResponse request(@RequestBody ActionRequest request) {
        return service.request(request);
    }

    @PostMapping("/{id}/approve")
    public ActionResponse approve(@PathVariable long id) {
        return service.approve(id);
    }

    @PostMapping("/{id}/reject")
    public ActionResponse reject(@PathVariable long id) {
        return service.reject(id);
    }

    public record ActionRequest(Long incidentId, String actionType, String payload, String requestedBy) {}

    public record ActionResponse(long id, String status, String result) {}
}

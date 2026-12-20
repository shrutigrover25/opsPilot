package com.example.opspilot.tools;

import java.util.Map;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/agent")
public class AgentController {

    private final AgentLoopService agent;

    public AgentController(AgentLoopService agent) {
        this.agent = agent;
    }

    @PostMapping("/run")
    public AgentLoopService.AgentResult run(@RequestBody Map<String, Object> request) {
        return agent.run(String.valueOf(request.getOrDefault("prompt", "")));
    }
}

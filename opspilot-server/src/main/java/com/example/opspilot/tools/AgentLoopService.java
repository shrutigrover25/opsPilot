package com.example.opspilot.tools;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

import com.example.opspilot.config.AiComponents;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

@Service
public class AgentLoopService {

    private final ChatClient chatClient;
    private final OpsPilotToolRegistry tools;
    private final ObjectMapper objectMapper;

    public AgentLoopService(AiComponents ai, OpsPilotToolRegistry tools, ObjectMapper objectMapper) {
        this.chatClient = ai.chatClient().orElse(null);
        this.tools = tools;
        this.objectMapper = objectMapper;
    }

    public AgentResult run(String prompt) {
        if (chatClient == null) {
            throw new IllegalStateException("AI agent is disabled; configure an AI chat model");
        }
        String toolDescriptions = tools.descriptions().toString();
        Map<String, Object> observations = new LinkedHashMap<>();
        for (int step = 0; step < 3; step++) {
            String response = chatClient.prompt()
                    .system("""
                            You are an investigation agent. Choose one available tool or return a final answer.
                            Return only JSON. Tool format:
                            {"tool":"tool_name","arguments":{"key":"value"}}
                            Final format:
                            {"final":"answer"}
                            Tools: """ + toolDescriptions)
                    .user(prompt + (observations.isEmpty() ? "" : "\nTool observations: " + observations))
                    .call()
                    .content();
            try {
                Map<String, Object> decision = objectMapper.readValue(stripCodeFence(response),
                        new TypeReference<>() {});
                if (decision.containsKey("final")) {
                    return new AgentResult(String.valueOf(decision.get("final")), observations);
                }
                String tool = String.valueOf(decision.get("tool"));
                Object arguments = decision.getOrDefault("arguments", Map.of());
                Object result = tools.execute(tool, objectMapper.convertValue(arguments,
                        new TypeReference<Map<String, Object>>() {}));
                observations.put(tool, result);
            } catch (Exception e) {
                return new AgentResult("Agent could not parse/execute its tool decision: " + e.getMessage(), observations);
            }
        }
        return new AgentResult("Agent stopped after the maximum of 3 tool steps.", observations);
    }

    private String stripCodeFence(String text) {
        String trimmed = text.trim();
        if (trimmed.startsWith("```")) {
            int first = trimmed.indexOf('\n');
            int last = trimmed.lastIndexOf("```");
            if (first >= 0 && last > first) {
                return trimmed.substring(first + 1, last).trim();
            }
        }
        return trimmed;
    }

    public record AgentResult(String answer, Map<String, Object> observations) {}
}

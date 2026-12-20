package com.example.opspilot.tools;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

@Component
public class OpsPilotToolRegistry {

    private final Map<String, OpsPilotTool> tools;

    public OpsPilotToolRegistry(List<OpsPilotTool> implementations) {
        tools = new LinkedHashMap<>();
        implementations.forEach(tool -> tools.put(tool.name(), tool));
    }

    public Map<String, String> descriptions() {
        Map<String, String> result = new LinkedHashMap<>();
        tools.forEach((name, tool) -> result.put(name, tool.description()));
        return result;
    }

    public Object execute(String name, Map<String, Object> arguments) {
        OpsPilotTool tool = tools.get(name);
        if (tool == null) {
            throw new IllegalArgumentException("unknown tool: " + name);
        }
        return tool.execute(arguments == null ? Map.of() : arguments);
    }
}

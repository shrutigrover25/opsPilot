package com.example.opspilot.tools;

import java.util.Map;

public interface OpsPilotTool {
    String name();

    String description();

    Object execute(Map<String, Object> arguments);
}

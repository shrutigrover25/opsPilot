package com.example.opspilot.tools;

import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/tools")
public class ToolController {

    private final OpsPilotToolRegistry registry;

    public ToolController(OpsPilotToolRegistry registry) {
        this.registry = registry;
    }

    @GetMapping
    public Map<String, String> list() {
        return registry.descriptions();
    }

    @PostMapping("/{name}")
    public Object execute(@PathVariable String name, @RequestBody(required = false) Map<String, Object> arguments) {
        return registry.execute(name, arguments);
    }
}

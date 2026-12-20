package com.example.opspilot.code;

import java.util.List;

public record ParsedSourceFile(String className, String path, String content, List<CodeChunk> chunks) {
}

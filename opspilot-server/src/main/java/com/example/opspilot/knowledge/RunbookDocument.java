package com.example.opspilot.knowledge;

import java.time.Instant;

public record RunbookDocument(long id, String title, String service, String source, Instant indexedAt) {}

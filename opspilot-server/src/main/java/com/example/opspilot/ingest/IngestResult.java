package com.example.opspilot.ingest;

public record IngestResult(int accepted, int errors, int newIncidents, int unparseable) {
}

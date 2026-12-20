package com.example.opspilot.code;

/**
 * A method (or a class outline) cut out of a source file, ready to be embedded.
 */
public record CodeChunk(String className, String member, String path, int startLine, int endLine, String code) {

    public String toEmbeddingText() {
        return "// " + path + " (lines " + startLine + "-" + endLine + ")\n"
                + "// " + className + (member == null ? "" : "#" + member) + "\n"
                + code;
    }
}

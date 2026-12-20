package com.example.opspilot.ingest;

/**
 * One "at ..." line of a stack trace. {@code line} is -1 when unknown.
 */
public record StackFrame(String className, String method, String file, int line) {

    /** Outer class name, without "$Inner" or "$$SpringCGLIB$$" suffixes. */
    public String topLevelClass() {
        int dollar = className.indexOf('$');
        return dollar < 0 ? className : className.substring(0, dollar);
    }

    public String simpleClassName() {
        String top = topLevelClass();
        return top.substring(top.lastIndexOf('.') + 1);
    }

    public String shortForm() {
        return simpleClassName() + "." + method + (line > 0 ? ":" + line : "");
    }

    @Override
    public String toString() {
        return className + "." + method + "(" + (file == null ? "Unknown Source" : file + (line > 0 ? ":" + line : "")) + ")";
    }
}

package com.example.opspilot.code;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ParseResult;
import com.github.javaparser.ParserConfiguration;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.CallableDeclaration;
import com.github.javaparser.ast.body.FieldDeclaration;
import com.github.javaparser.ast.body.TypeDeclaration;

/**
 * Cuts a Java file into chunks the vector store can search: one chunk per method or constructor,
 * plus one outline per class (signature, fields and method signatures).
 */
public final class JavaSourceChunker {

    private static final int MAX_CHUNK_LINES = 120;

    private final JavaParser parser = new JavaParser(
            new ParserConfiguration().setLanguageLevel(ParserConfiguration.LanguageLevel.JAVA_21));

    public Optional<ParsedSourceFile> parse(String path, String content) {
        ParseResult<CompilationUnit> result = parser.parse(content);
        if (result.getResult().isEmpty()) {
            return Optional.empty();
        }
        CompilationUnit unit = result.getResult().get();
        String pkg = unit.getPackageDeclaration().map(p -> p.getNameAsString() + ".").orElse("");
        List<TypeDeclaration<?>> topLevel = unit.getTypes();
        if (topLevel.isEmpty()) {
            return Optional.empty();
        }
        // The file's primary class is the public one, or the one named like the file.
        String fileName = path.substring(path.lastIndexOf('/') + 1).replace(".java", "");
        TypeDeclaration<?> primary = topLevel.stream()
                .filter(t -> t.getNameAsString().equals(fileName))
                .findFirst().orElse(topLevel.get(0));

        String[] lines = content.split("\\R", -1);
        List<CodeChunk> chunks = new ArrayList<>();
        for (TypeDeclaration<?> type : unit.findAll(TypeDeclaration.class)) {
            String className = pkg + qualifiedName(type);
            chunks.add(outline(type, className, path));
            for (Object member : type.getMembers()) {
                if (member instanceof CallableDeclaration<?> callable) {
                    chunk(callable, className, path, lines).ifPresent(chunks::add);
                }
            }
        }
        return Optional.of(new ParsedSourceFile(pkg + primary.getNameAsString(), path, content, chunks));
    }

    private static String qualifiedName(TypeDeclaration<?> type) {
        StringBuilder name = new StringBuilder(type.getNameAsString());
        Optional<Node> parent = type.getParentNode();
        while (parent.isPresent()) {
            if (parent.get() instanceof TypeDeclaration<?> outer) {
                name.insert(0, outer.getNameAsString() + "$");
            }
            parent = parent.get().getParentNode();
        }
        return name.toString();
    }

    private static Optional<CodeChunk> chunk(CallableDeclaration<?> callable, String className, String path, String[] lines) {
        if (callable.getRange().isEmpty()) {
            return Optional.empty();
        }
        int start = callable.getRange().get().begin.line;
        int end = callable.getRange().get().end.line;
        int last = Math.min(end, Math.min(lines.length, start + MAX_CHUNK_LINES - 1));
        StringBuilder code = new StringBuilder();
        for (int i = start; i <= last; i++) {
            code.append(lines[i - 1]).append('\n');
        }
        if (last < end) {
            code.append("    // ... ").append(end - last).append(" more lines\n");
        }
        String member = callable.getNameAsString() + "(" + callable.getParameters().stream()
                .map(p -> p.getType().asString()).collect(Collectors.joining(", ")) + ")";
        return Optional.of(new CodeChunk(className, member, path, start, end, code.toString().stripTrailing()));
    }

    private static CodeChunk outline(TypeDeclaration<?> type, String className, String path) {
        StringBuilder code = new StringBuilder();
        type.getAnnotations().forEach(a -> code.append(a).append('\n'));
        code.append(type.isPublic() ? "public " : "")
                .append(type.isClassOrInterfaceDeclaration() && type.asClassOrInterfaceDeclaration().isInterface()
                        ? "interface " : type.isEnumDeclaration() ? "enum " : type.isRecordDeclaration() ? "record " : "class ")
                .append(type.getNameAsString()).append(" {\n");
        for (Object member : type.getMembers()) {
            if (member instanceof FieldDeclaration field) {
                code.append("    ").append(field.toString().replace('\n', ' ')).append('\n');
            } else if (member instanceof CallableDeclaration<?> callable) {
                code.append("    ").append(callable.getDeclarationAsString(true, true, true)).append(";\n");
            }
        }
        code.append('}');
        int start = type.getRange().map(r -> r.begin.line).orElse(1);
        int end = type.getRange().map(r -> r.end.line).orElse(start);
        return new CodeChunk(className, null, path, start, end, code.toString());
    }
}

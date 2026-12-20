package com.example.opspilot.code;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.errors.GitAPIException;
import org.springframework.stereotype.Component;

@Component
public class GitCloner {

    /** Clones only the latest commit of one branch into a temporary folder. */
    public Path cloneShallow(String url, String branch) {
        if (url == null || !(url.startsWith("https://") || url.startsWith("git@"))) {
            throw new IllegalArgumentException("only https:// or git@ repository urls are supported");
        }
        try {
            Path dir = Files.createTempDirectory("copilot-src-");
            try (Git ignored = Git.cloneRepository()
                    .setURI(url)
                    .setBranch(branch)
                    .setDepth(1)
                    .setDirectory(dir.toFile())
                    .call()) {
                return dir;
            }
        } catch (IOException | GitAPIException e) {
            throw new IllegalStateException("could not clone " + url + ": " + e.getMessage(), e);
        }
    }
}

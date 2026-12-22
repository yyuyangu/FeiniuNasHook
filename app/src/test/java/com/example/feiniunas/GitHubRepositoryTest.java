package com.example.feiniunas;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class GitHubRepositoryTest {
    @Test
    public void normalizesPublicRepositoryUrl() {
        assertEquals("https://github.com/yyuyangu/FeiniuNasHook",
                GitHubUpdateChecker.normalizeRepository("https://github.com/yyuyangu/FeiniuNasHook"));
        assertEquals("https://github.com/example/project",
                GitHubUpdateChecker.normalizeRepository("https://www.github.com/example/project.git"));
        assertEquals("https://github.com/example/project",
                GitHubUpdateChecker.normalizeRepository("http://github.com/example/project/"));
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsNonGitHubHost() {
        GitHubUpdateChecker.normalizeRepository("https://example.com/owner/repository");
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsIncompleteRepositoryPath() {
        GitHubUpdateChecker.normalizeRepository("https://github.com/owner");
    }
}

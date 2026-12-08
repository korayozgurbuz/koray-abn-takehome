package com.automation.gitlab.config;

import java.util.Optional;

/**
 * Central place for runtime configuration.
 *
 * <p>Values are read from JVM system properties first and environment variables second,
 * so they can be overridden with {@code -DGITLAB_BASE_URL=...} locally or set as secrets in CI.
 * The token is never stored in the repository.
 */
public final class TestConfig {

    private static final String DEFAULT_BASE_URL = "https://gitlab.com/api/v4";

    private TestConfig() {
    }

    /** Base URL of the GitLab REST API, e.g. {@code https://gitlab.com/api/v4}. */
    public static String baseUrl() {
        return read("GITLAB_BASE_URL").orElse(DEFAULT_BASE_URL);
    }

    /** Personal access token or OAuth2 access token with the {@code api} scope. */
    public static String token() {
        return read("GITLAB_TOKEN").orElseThrow(() -> new IllegalStateException(
                "GITLAB_TOKEN is not set. Create a GitLab personal access token with the 'api' scope and expose it "
                        + "as the GITLAB_TOKEN environment variable (see 'Running the tests' in README.md)."));
    }

    private static Optional<String> read(String key) {
        return Optional.ofNullable(System.getProperty(key, System.getenv(key)))
                .filter(value -> !value.isBlank());
    }
}

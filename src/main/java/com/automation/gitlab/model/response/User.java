package com.automation.gitlab.model.response;

/** User reference as embedded in issues and returned by {@code GET /user}. */
public record User(long id, String username, String name) {
}

package com.automation.gitlab.model.response;

/** Subset of the project resource needed to host the test issues. */
public record Project(long id, String name, String pathWithNamespace, String webUrl) {
}

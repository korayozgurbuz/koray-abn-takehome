package com.automation.gitlab.constants;

/** Relative REST paths under the API base URL. */
public final class Endpoints {

    public static final String CURRENT_USER = "/user";
    public static final String PROJECTS = "/projects";
    public static final String PROJECT = "/projects/{projectId}";
    public static final String ISSUES = "/projects/{projectId}/issues";
    public static final String ISSUE = "/projects/{projectId}/issues/{issueIid}";

    private Endpoints() {
    }
}

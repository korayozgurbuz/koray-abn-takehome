package com.automation.gitlab.model.request;

import com.automation.gitlab.constants.IssueType;
import com.automation.gitlab.constants.StateEvent;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Value;

import java.time.LocalDate;

/**
 * Body for {@code POST /projects/:id/issues} and {@code PUT /projects/:id/issues/:issue_iid}.
 *
 * <p>Both endpoints accept the same attributes, so one builder serves both. Null fields are not
 * serialised, which lets a test send exactly the attributes it cares about. Invalid values
 * (wrong types, unknown enum values) are sent as raw maps from the tests instead.
 */
@Value
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class IssueRequest {
    String title;
    String description;
    /** Comma-separated label names; replaces all labels on update. */
    String labels;
    String addLabels;
    String removeLabels;
    LocalDate dueDate;
    Boolean confidential;
    Boolean discussionLocked;
    IssueType issueType;
    StateEvent stateEvent;
    /** Custom IID; only honoured for project owners and administrators. */
    Long iid;
}

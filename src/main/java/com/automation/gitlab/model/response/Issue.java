package com.automation.gitlab.model.response;

import com.automation.gitlab.constants.IssueState;
import com.automation.gitlab.constants.IssueType;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/** Subset of the issue resource that the tests assert on. */
public record Issue(
        long id,
        long iid,
        long projectId,
        String title,
        String description,
        IssueState state,
        List<String> labels,
        boolean confidential,
        Boolean discussionLocked,
        LocalDate dueDate,
        IssueType issueType,
        User author,
        List<User> assignees,
        User closedBy,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt,
        OffsetDateTime closedAt,
        String webUrl) {
}

package com.automation.gitlab.tests.issues;

import com.automation.gitlab.base.BaseApiTest;
import com.automation.gitlab.constants.IssueState;
import com.automation.gitlab.constants.StateEvent;
import com.automation.gitlab.data.TestData;
import com.automation.gitlab.model.request.IssueRequest;
import com.automation.gitlab.model.response.Issue;
import org.testng.annotations.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end CRUD flow on a single issue, the way a real client would use the API.
 * The focused tests in the other classes cover each step in isolation.
 */
public class IssueLifecycleTests extends BaseApiTest {

    /**
     * Given a new issue
     * When it is created, read, updated, closed, reopened and finally deleted
     * Then every step returns the expected status and the state seen by the next read matches
     * what the previous write did.
     */
    @Test(description = "Create, read, update, close, reopen and delete one issue")
    public void fullIssueLifecycle() {
        // Create
        Issue created = createIssue(IssueRequest.builder()
                .title(TestData.uniqueTitle("Lifecycle"))
                .labels("lifecycle")
                .build());

        // Read
        Issue read = issues.get(projectId(), created.iid()).then().statusCode(200).extract().as(Issue.class);
        assertThat(read.title()).isEqualTo(created.title());

        // Update
        String newTitle = TestData.uniqueTitle("Lifecycle updated");
        issues.update(projectId(), created.iid(), IssueRequest.builder().title(newTitle).build()).then().statusCode(200);
        assertThat(issues.get(projectId(), created.iid()).as(Issue.class).title()).isEqualTo(newTitle);

        // Close
        issues.update(projectId(), created.iid(), IssueRequest.builder().stateEvent(StateEvent.CLOSE).build()).then().statusCode(200);
        assertThat(issues.get(projectId(), created.iid()).as(Issue.class).state()).isEqualTo(IssueState.CLOSED);

        // Reopen
        issues.update(projectId(), created.iid(), IssueRequest.builder().stateEvent(StateEvent.REOPEN).build()).then().statusCode(200);
        assertThat(issues.get(projectId(), created.iid()).as(Issue.class).state()).isEqualTo(IssueState.OPENED);

        // Delete
        issues.delete(projectId(), created.iid()).then().statusCode(204);
        assertThat(issues.get(projectId(), created.iid()).statusCode()).isEqualTo(404);
    }
}

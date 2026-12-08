package com.automation.gitlab.tests.issues;

import com.automation.gitlab.base.BaseApiTest;
import com.automation.gitlab.constants.IssueState;
import com.automation.gitlab.constants.StateEvent;
import com.automation.gitlab.data.TestData;
import com.automation.gitlab.model.request.IssueRequest;
import com.automation.gitlab.model.response.Issue;
import io.restassured.response.Response;
import org.assertj.core.api.SoftAssertions;
import org.testng.annotations.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Tests for {@code PUT /projects/:id/issues/:issue_iid}. */
public class UpdateIssueTests extends BaseApiTest {

    /**
     * Given an existing issue
     * When its title and description are changed
     * Then the new values are returned, the IID is unchanged and {@code updated_at} moves forward.
     */
    @Test(description = "Update title and description")
    public void updateTitleAndDescription() {
        Issue original = createIssue("Before update");
        String newTitle = TestData.uniqueTitle("After update");

        Issue updated = update(original.iid(), IssueRequest.builder().title(newTitle).description("updated").build());

        SoftAssertions.assertSoftly(softly -> {
            softly.assertThat(updated.iid()).isEqualTo(original.iid());
            softly.assertThat(updated.title()).isEqualTo(newTitle);
            softly.assertThat(updated.description()).isEqualTo("updated");
            softly.assertThat(updated.updatedAt()).isAfter(original.updatedAt());
        });
    }

    /**
     * Given an open issue
     * When it is closed with {@code state_event=close}
     * Then its state is closed and {@code closed_at}/{@code closed_by} record who closed it and when.
     */
    @Test(description = "Close an issue")
    public void closeIssue() {
        Issue issue = createIssue("To close");

        Issue closed = update(issue.iid(), IssueRequest.builder().stateEvent(StateEvent.CLOSE).build());

        SoftAssertions.assertSoftly(softly -> {
            softly.assertThat(closed.state()).isEqualTo(IssueState.CLOSED);
            softly.assertThat(closed.closedAt()).isNotNull();
            softly.assertThat(closed.closedBy().id()).isEqualTo(currentUser().id());
        });
    }

    /**
     * Given a closed issue
     * When it is reopened with {@code state_event=reopen}
     * Then it is open again and the closing metadata is cleared.
     */
    @Test(description = "Reopen a closed issue")
    public void reopenIssue() {
        Issue issue = createIssue("To reopen");
        update(issue.iid(), IssueRequest.builder().stateEvent(StateEvent.CLOSE).build());

        Issue reopened = update(issue.iid(), IssueRequest.builder().stateEvent(StateEvent.REOPEN).build());

        assertThat(reopened.state()).isEqualTo(IssueState.OPENED);
        assertThat(reopened.closedAt()).isNull();
        assertThat(reopened.closedBy()).isNull();
    }

    /**
     * Given an issue that is already closed
     * When it is closed again
     * Then the call succeeds and the issue simply stays closed (idempotent).
     */
    @Test(description = "Closing an already closed issue is idempotent")
    public void closeAlreadyClosedIssue() {
        Issue issue = createIssue("Close twice");
        Issue firstClose = update(issue.iid(), IssueRequest.builder().stateEvent(StateEvent.CLOSE).build());

        Issue secondClose = update(issue.iid(), IssueRequest.builder().stateEvent(StateEvent.CLOSE).build());

        assertThat(secondClose.state()).isEqualTo(IssueState.CLOSED);
        assertThat(secondClose.closedAt()).isEqualTo(firstClose.closedAt());
    }

    /**
     * Given an issue with labels {@code a,b}
     * When {@code add_labels=c} and {@code remove_labels=a} are sent together
     * Then the issue ends up with exactly {@code b,c}, without the client sending the full list.
     */
    @Test(description = "Add and remove labels incrementally")
    public void addAndRemoveLabels() {
        Issue issue = createIssue(IssueRequest.builder().title(TestData.uniqueTitle("Labels")).labels("a,b").build());

        Issue updated = update(issue.iid(), IssueRequest.builder().addLabels("c").removeLabels("a").build());

        assertThat(updated.labels()).containsExactlyInAnyOrder("b", "c");
    }

    /**
     * Given an issue with labels
     * When {@code labels} is set to an empty string
     * Then all labels are removed.
     */
    @Test(description = "Clear all labels with an empty labels value")
    public void clearLabels() {
        Issue issue = createIssue(IssueRequest.builder().title(TestData.uniqueTitle("Clear labels")).labels("x,y").build());

        Issue updated = update(issue.iid(), IssueRequest.builder().labels("").build());

        assertThat(updated.labels()).isEmpty();
    }

    /**
     * Given a public issue
     * When it is made confidential and its discussion is locked
     * Then both flags are persisted.
     */
    @Test(description = "Toggle confidentiality and discussion lock")
    public void toggleConfidentialAndLock() {
        Issue issue = createIssue("Flags");

        Issue updated = update(issue.iid(), IssueRequest.builder().confidential(true).discussionLocked(true).build());

        assertThat(updated.confidential()).isTrue();
        assertThat(updated.discussionLocked()).isTrue();
    }

    /**
     * Given an existing issue
     * When an update is sent without any attribute
     * Then the API rejects it with 400, because at least one attribute is required.
     */
    @Test(description = "Reject an update without any attribute")
    public void rejectEmptyUpdate() {
        Issue issue = createIssue("Empty update");

        Response response = issues.update(projectId(), issue.iid(), Map.of());

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(response.asString()).contains("at least one parameter must be provided");
    }

    /**
     * Given an existing issue
     * When {@code state_event} has an unsupported value
     * Then the API rejects it with 400 and the issue state is unchanged.
     */
    @Test(description = "Reject an unknown state_event")
    public void rejectUnknownStateEvent() {
        Issue issue = createIssue("Bad state event");

        Response response = issues.update(projectId(), issue.iid(), Map.of("state_event", "archive"));

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(response.asString()).contains("state_event");
        assertThat(issues.get(projectId(), issue.iid()).as(Issue.class).state()).isEqualTo(IssueState.OPENED);
    }

    /**
     * Given an existing issue
     * When its title is updated to 256 characters
     * Then the update is rejected with 400 and the original title is kept.
     */
    @Test(description = "Reject a title update over 255 characters")
    public void rejectTooLongTitleOnUpdate() {
        Issue issue = createIssue("Keep my title");

        Response response = issues.update(projectId(), issue.iid(),
                IssueRequest.builder().title(TestData.stringOfLength(TestData.TITLE_MAX_LENGTH + 1)).build());

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(issues.get(projectId(), issue.iid()).as(Issue.class).title()).isEqualTo(issue.title());
    }

    /**
     * Given an IID that does not exist
     * When it is updated
     * Then the API answers 404.
     */
    @Test(description = "Return 404 when updating a non-existent issue")
    public void updateNonExistentIssue() {
        Response response = issues.update(projectId(), Integer.MAX_VALUE, IssueRequest.builder().title("ghost").build());

        assertThat(response.statusCode()).isEqualTo(404);
    }

    private Issue update(long iid, IssueRequest request) {
        return issues.update(projectId(), iid, request).then().statusCode(200).extract().as(Issue.class);
    }
}

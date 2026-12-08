package com.automation.gitlab.tests.issues;

import com.automation.gitlab.base.BaseApiTest;
import com.automation.gitlab.data.TestData;
import com.automation.gitlab.model.request.IssueRequest;
import com.automation.gitlab.model.response.Issue;
import io.restassured.response.Response;
import org.testng.annotations.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Tests for {@code DELETE /projects/:id/issues/:issue_iid}. */
public class DeleteIssueTests extends BaseApiTest {

    /**
     * Given an existing issue
     * When the project owner deletes it
     * Then the API answers 204 with an empty body and the issue can no longer be fetched.
     */
    @Test(description = "Delete an issue and verify it is gone")
    public void deleteIssue() {
        Issue issue = createIssue("To delete");

        Response response = issues.delete(projectId(), issue.iid());

        assertThat(response.statusCode()).isEqualTo(204);
        assertThat(response.asString()).isEmpty();
        assertThat(issues.get(projectId(), issue.iid()).statusCode()).isEqualTo(404);
    }

    /**
     * Given a labelled issue that has been deleted
     * When issues with that label are listed
     * Then the deleted issue is not part of the result.
     */
    @Test(description = "A deleted issue disappears from list results")
    public void deletedIssueIsNotListed() {
        String label = TestData.uniqueLabel();
        Issue issue = createIssue(IssueRequest.builder().title(TestData.uniqueTitle("Listed then deleted")).labels(label).build());

        issues.delete(projectId(), issue.iid()).then().statusCode(204);

        assertThat(issues.list(projectId(), Map.of("labels", label)).as(Issue[].class)).isEmpty();
    }

    /**
     * Given an issue that was already deleted
     * When it is deleted a second time
     * Then the API answers 404 rather than pretending to delete it again.
     */
    @Test(description = "Deleting the same issue twice returns 404")
    public void deleteTwice() {
        Issue issue = createIssue("Delete twice");
        issues.delete(projectId(), issue.iid()).then().statusCode(204);

        assertThat(issues.delete(projectId(), issue.iid()).statusCode()).isEqualTo(404);
    }

    /**
     * Given an IID that was never assigned
     * When it is deleted
     * Then the API answers 404.
     */
    @Test(description = "Return 404 when deleting a non-existent issue")
    public void deleteNonExistentIssue() {
        assertThat(issues.delete(projectId(), Integer.MAX_VALUE).statusCode()).isEqualTo(404);
    }

    /**
     * Given an issue that has been deleted
     * When a new issue is created
     * Then the deleted IID is not reused; the new issue gets a higher one (not necessarily the next,
     * because other test classes create issues in the same project in parallel).
     */
    @Test(description = "Deleted IIDs are not reused")
    public void deletedIidIsNotReused() {
        Issue deleted = createIssue("Gap");
        issues.delete(projectId(), deleted.iid()).then().statusCode(204);

        Issue next = createIssue("After gap");

        assertThat(next.iid()).isGreaterThan(deleted.iid());
    }
}

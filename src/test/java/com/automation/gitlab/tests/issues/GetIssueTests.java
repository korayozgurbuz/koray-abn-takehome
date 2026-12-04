package com.automation.gitlab.tests.issues;

import com.automation.gitlab.base.BaseApiTest;
import com.automation.gitlab.constants.IssueType;
import com.automation.gitlab.data.TestData;
import com.automation.gitlab.model.request.IssueRequest;
import com.automation.gitlab.model.response.Issue;
import io.restassured.response.Response;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/** Tests for {@code GET /projects/:id/issues/:issue_iid}. */
public class GetIssueTests extends BaseApiTest {

    /**
     * Given an existing issue
     * When it is fetched by its IID
     * Then the API returns 200 and exactly the same resource the create call returned.
     */
    @Test(description = "Fetch an existing issue by IID")
    public void getExistingIssue() {
        Issue created = createIssue(IssueRequest.builder()
                .title(TestData.uniqueTitle("Get"))
                .description("read me")
                .labels("read")
                .dueDate(LocalDate.now().plusDays(1))
                .issueType(IssueType.TASK)
                .build());

        Response response = issues.get(projectId(), created.iid());

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.as(Issue.class)).usingRecursiveComparison().isEqualTo(created);
    }

    /**
     * Given an IID that was never assigned in the project
     * When it is fetched
     * Then the API answers 404 Not Found.
     */
    @Test(description = "Return 404 for an IID that does not exist")
    public void getNonExistentIssue() {
        Response response = issues.get(projectId(), Integer.MAX_VALUE);

        assertThat(response.statusCode()).isEqualTo(404);
        assertThat(response.asString()).contains("404 Not found");
    }

    @DataProvider
    public Object[][] outOfRangeIids() {
        return new Object[][]{{"0"}, {"-1"}};
    }

    /**
     * Given an IID that is zero or negative (well-formed integers that can never be assigned)
     * When it is fetched
     * Then the API answers 404 Not Found.
     */
    @Test(dataProvider = "outOfRangeIids", description = "Return 404 for zero and negative IIDs")
    public void getWithOutOfRangeIid(String iid) {
        assertThat(issues.get(projectId(), iid).statusCode()).isEqualTo(404);
    }

    /**
     * Given an IID that is not a number
     * When it is fetched
     * Then the API rejects the request with 400 and names the parameter, instead of a 404.
     */
    @Test(description = "Reject a non-numeric IID with 400")
    public void getWithNonNumericIid() {
        Response response = issues.get(projectId(), "abc");

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(response.asString()).contains("issue_iid is invalid");
    }

    /**
     * Given an existing issue
     * When it is fetched with a fractional IID such as {@code 7.5}
     * Then GitLab truncates the value to the integer part and returns issue 7. Pins down
     * observed (lenient) parameter coercion rather than a 400.
     */
    @Test(description = "A fractional IID is truncated to its integer part")
    public void fractionalIidIsTruncated() {
        Issue created = createIssue("Fractional");

        Response response = issues.get(projectId(), created.iid() + ".5");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.as(Issue.class).id()).isEqualTo(created.id());
    }

    /**
     * Given an existing issue
     * When it is fetched with the project's URL-encoded path instead of its numeric ID
     * Then the same issue is returned, because both identifiers are supported.
     */
    @Test(description = "Fetch an issue using the URL-encoded project path")
    public void getIssueByProjectPath() {
        Issue created = createIssue("By path");

        Response response = issues.getByProjectPath(projectPath(), created.iid());

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.as(Issue.class).id()).isEqualTo(created.id());
    }
}

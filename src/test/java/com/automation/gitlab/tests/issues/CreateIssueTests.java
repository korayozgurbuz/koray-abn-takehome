package com.automation.gitlab.tests.issues;

import com.automation.gitlab.base.BaseApiTest;
import com.automation.gitlab.constants.IssueState;
import com.automation.gitlab.constants.IssueType;
import com.automation.gitlab.data.TestData;
import com.automation.gitlab.model.request.IssueRequest;
import com.automation.gitlab.model.response.Issue;
import io.restassured.response.Response;
import org.assertj.core.api.SoftAssertions;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import java.time.LocalDate;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for {@code POST /projects/:id/issues}.
 *
 * <p>Covers the happy path, field round-tripping, title length boundaries, unusual characters
 * and validation of malformed input.
 */
public class CreateIssueTests extends BaseApiTest {

    /**
     * Given only the mandatory {@code title}
     * When the issue is created
     * Then the API returns 201 with an open issue authored by the token owner, and the optional
     * fields left out are empty or at their defaults.
     */
    @Test(description = "Create an issue with only the required title")
    public void createIssueWithOnlyTitle() {
        String title = TestData.uniqueTitle("Minimal issue");

        Response response = issues.create(projectId(), IssueRequest.builder().title(title).build());

        assertThat(response.statusCode()).isEqualTo(201);
        Issue issue = response.as(Issue.class);
        SoftAssertions.assertSoftly(softly -> {
            softly.assertThat(issue.title()).isEqualTo(title);
            softly.assertThat(issue.projectId()).isEqualTo(projectId());
            softly.assertThat(issue.state()).isEqualTo(IssueState.OPENED);
            softly.assertThat(issue.author().id()).isEqualTo(currentUser().id());
            softly.assertThat(issue.description()).isNull();
            softly.assertThat(issue.labels()).isEmpty();
            softly.assertThat(issue.confidential()).isFalse();
            softly.assertThat(issue.issueType()).isEqualTo(IssueType.ISSUE);
            softly.assertThat(issue.closedAt()).isNull();
            softly.assertThat(issue.createdAt()).isNotNull();
            softly.assertThat(issue.webUrl()).endsWith("/-/work_items/" + issue.iid());
        });
    }

    /**
     * Given a request with every commonly used optional attribute set
     * When the issue is created
     * Then each attribute is stored and echoed back exactly as sent.
     */
    @Test(description = "Create an issue with description, labels, due date, confidentiality and type")
    public void createIssueWithOptionalFields() {
        LocalDate dueDate = LocalDate.now().plusDays(14);
        IssueRequest request = IssueRequest.builder()
                .title(TestData.uniqueTitle("Full issue"))
                .description(TestData.MARKDOWN_DESCRIPTION)
                .labels("bug,priority::high")
                .dueDate(dueDate)
                .confidential(true)
                .issueType(IssueType.INCIDENT)
                .build();

        Issue issue = createIssue(request);

        SoftAssertions.assertSoftly(softly -> {
            softly.assertThat(issue.description()).isEqualTo(TestData.MARKDOWN_DESCRIPTION);
            softly.assertThat(issue.labels()).containsExactlyInAnyOrder("bug", "priority::high");
            softly.assertThat(issue.dueDate()).isEqualTo(dueDate);
            softly.assertThat(issue.confidential()).isTrue();
            softly.assertThat(issue.issueType()).isEqualTo(IssueType.INCIDENT);
        });
    }

    /**
     * Given two issues created one after the other in the same project
     * When their internal IDs are compared
     * Then the second IID is higher, while global IDs stay unique. (Not necessarily +1: other
     * test classes create issues in the same project in parallel.)
     */
    @Test(description = "IIDs increase within a project and global IDs are unique")
    public void iidsIncreaseWithinProject() {
        Issue first = createIssue("Sequential 1");
        Issue second = createIssue("Sequential 2");

        assertThat(second.iid()).isGreaterThan(first.iid());
        assertThat(second.id()).isNotEqualTo(first.id());
    }

    /**
     * Given a request body without {@code title}
     * When the issue is created
     * Then the API rejects it with 400 and names the missing parameter.
     */
    @Test(description = "Reject an issue without a title")
    public void rejectIssueWithoutTitle() {
        Response response = issues.create(projectId(), Map.of("description", "no title"));

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(response.asString()).contains("title is missing");
    }

    @DataProvider
    public Object[][] blankTitles() {
        return new Object[][]{{""}, {"   "}, {"\t\n"}};
    }

    /**
     * Given a title that is empty or consists only of whitespace
     * When the issue is created
     * Then the API rejects it with 400 because a title must contain visible text.
     */
    @Test(dataProvider = "blankTitles", description = "Reject blank and whitespace-only titles")
    public void rejectBlankTitle(String title) {
        Response response = issues.create(projectId(), IssueRequest.builder().title(title).build());

        assertThat(response.statusCode()).isEqualTo(400);
    }

    @DataProvider
    public Object[][] validTitleLengths() {
        return new Object[][]{{1}, {TestData.TITLE_MAX_LENGTH}};
    }

    /**
     * Given a title at the lower (1) or upper (255) length boundary
     * When the issue is created
     * Then it is accepted and stored without truncation.
     */
    @Test(dataProvider = "validTitleLengths", description = "Accept titles at the length boundaries (1 and 255)")
    public void acceptTitleAtLengthBoundary(int length) {
        String title = TestData.stringOfLength(length);

        Issue issue = createIssue(IssueRequest.builder().title(title).build());

        assertThat(issue.title()).hasSize(length).isEqualTo(title);
    }

    /**
     * Given a title one character over the 255 limit
     * When the issue is created
     * Then the API rejects it with 400 and explains the maximum length.
     */
    @Test(description = "Reject a title longer than 255 characters")
    public void rejectTitleOverMaxLength() {
        String title = TestData.stringOfLength(TestData.TITLE_MAX_LENGTH + 1);

        Response response = issues.create(projectId(), IssueRequest.builder().title(title).build());

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(response.asString()).contains("too long");
    }

    @DataProvider
    public Object[][] unusualTitles() {
        return new Object[][]{
                {"unicode and emoji", TestData.UNICODE_TITLE},
                {"right-to-left scripts", TestData.RTL_TITLE},
                {"HTML/script injection", TestData.HTML_INJECTION_TITLE},
                {"SQL injection", TestData.SQL_INJECTION_TITLE},
        };
    }

    /**
     * Given a title with unicode, RTL text or injection payloads
     * When the issue is created and read back
     * Then the title is stored verbatim: not escaped, not stripped, and not interpreted.
     */
    @Test(dataProvider = "unusualTitles", description = "Store unusual and malicious-looking titles verbatim")
    public void storeUnusualTitlesVerbatim(String scenario, String title) {
        Issue created = createIssue(IssueRequest.builder().title(title).build());

        Issue fetched = issues.get(projectId(), created.iid()).then().statusCode(200).extract().as(Issue.class);

        assertThat(fetched.title()).as(scenario).isEqualTo(title);
    }

    /**
     * Given a comma-separated label list with duplicates and surrounding whitespace
     * When the issue is created
     * Then labels are trimmed and deduplicated.
     */
    @Test(description = "Trim and deduplicate labels")
    public void normaliseLabels() {
        Issue issue = createIssue(IssueRequest.builder()
                .title(TestData.uniqueTitle("Labels"))
                .labels(" backend , backend,api ")
                .build());

        assertThat(issue.labels()).containsExactlyInAnyOrder("backend", "api");
    }

    /**
     * Given a custom {@code iid} sent by the project owner
     * When the issue is created, and a second issue reuses the same IID
     * Then the first is created with that IID and the second is rejected as a conflict.
     */
    @Test(description = "Honour a custom IID for the owner and reject a duplicate IID")
    public void customIidAndDuplicateIid() {
        long customIid = 10_000 + (System.nanoTime() % 1_000);

        Issue issue = createIssue(IssueRequest.builder().title(TestData.uniqueTitle("Custom IID")).iid(customIid).build());
        Response duplicate = issues.create(projectId(),
                IssueRequest.builder().title(TestData.uniqueTitle("Duplicate IID")).iid(customIid).build());

        assertThat(issue.iid()).isEqualTo(customIid);
        assertThat(duplicate.statusCode()).isEqualTo(409);
    }

    @DataProvider
    public Object[][] invalidAttributes() {
        return new Object[][]{
                {"issue_type", "bug", "issue_type"},
                {"confidential", "maybe", "confidential"},
        };
    }

    /**
     * Given an attribute with a value of the wrong type or outside its allowed set
     * When the issue is created
     * Then the API rejects it with 400 and names the offending attribute.
     */
    @Test(dataProvider = "invalidAttributes", description = "Reject attributes with invalid values")
    public void rejectInvalidAttribute(String attribute, Object value, String expectedInError) {
        Response response = issues.create(projectId(),
                Map.of("title", TestData.uniqueTitle("Invalid " + attribute), attribute, value));

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(response.asString()).contains(expectedInError);
    }

    @DataProvider
    public Object[][] silentlyIgnoredAttributes() {
        return new Object[][]{
                {"due_date", "2025-13-45"},
                {"due_date", "not-a-date"},
                {"assignee_ids", "abc"},
        };
    }

    /**
     * Given an invalid {@code due_date} or {@code assignee_ids} value
     * When the issue is created
     * Then GitLab does NOT reject the request: it returns 201 and silently drops the value.
     * This pins down observed behaviour; a client sending a typo'd date gets no error and no
     * due date, which is worth flagging to API consumers.
     */
    @Test(dataProvider = "silentlyIgnoredAttributes", description = "Invalid due_date / assignee_ids are silently ignored")
    public void invalidValueIsSilentlyIgnored(String attribute, String value) {
        Response response = issues.create(projectId(),
                Map.of("title", TestData.uniqueTitle("Ignored " + attribute), attribute, value));

        assertThat(response.statusCode()).isEqualTo(201);
        Issue issue = response.as(Issue.class);
        assertThat(issue.dueDate()).isNull();
        assertThat(issue.assignees()).isEmpty();
    }

    /**
     * Given a description that ends with blank lines and spaces
     * When the issue is created
     * Then the trailing whitespace is trimmed while the content itself is kept.
     */
    @Test(description = "Trailing whitespace in the description is trimmed")
    public void trailingWhitespaceInDescriptionIsTrimmed() {
        Issue issue = createIssue(IssueRequest.builder()
                .title(TestData.uniqueTitle("Whitespace"))
                .description("body text\n\n   ")
                .build());

        assertThat(issue.description()).isEqualTo("body text");
    }

    /**
     * Given a project ID that does not exist
     * When an issue is created in it
     * Then the API answers 404 instead of creating anything.
     */
    @Test(description = "Return 404 when the project does not exist")
    public void createInNonExistentProject() {
        Response response = issues.create(Long.MAX_VALUE, IssueRequest.builder().title("orphan").build());

        assertThat(response.statusCode()).isEqualTo(404);
        assertThat(response.asString()).contains("Project Not Found");
    }
}

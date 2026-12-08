package com.automation.gitlab.tests.issues;

import com.automation.gitlab.base.BaseApiTest;
import com.automation.gitlab.constants.IssueState;
import com.automation.gitlab.constants.StateEvent;
import com.automation.gitlab.data.TestData;
import com.automation.gitlab.model.request.IssueRequest;
import com.automation.gitlab.model.response.Issue;
import io.restassured.response.Response;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for {@code GET /projects/:id/issues}: filters, search, sorting and pagination.
 *
 * <p>Every test tags its issues with a unique label and filters on it, so results are not
 * affected by issues created by other tests in the same sandbox project.
 */
public class ListIssuesTests extends BaseApiTest {

    /**
     * Given three issues sharing a unique label and one issue without it
     * When issues are listed filtered by that label
     * Then exactly the three labelled issues are returned.
     */
    @Test(description = "Filter issues by label")
    public void filterByLabel() {
        String label = TestData.uniqueLabel();
        List<Long> labelled = createLabelledIssues(label, 3);
        createIssue("Unlabelled");

        List<Issue> result = list(Map.of("labels", label));

        assertThat(result).extracting(Issue::iid).containsExactlyInAnyOrderElementsOf(labelled);
    }

    /**
     * Given one open and one closed issue with the same label
     * When issues are listed with {@code state=opened}, {@code closed} and {@code all}
     * Then each state filter returns only the matching issues.
     */
    @Test(description = "Filter issues by state")
    public void filterByState() {
        String label = TestData.uniqueLabel();
        Issue open = createIssue(labelled(label));
        Issue closed = createIssue(labelled(label));
        issues.update(projectId(), closed.iid(), IssueRequest.builder().stateEvent(StateEvent.CLOSE).build())
                .then().statusCode(200);

        assertThat(list(Map.of("labels", label, "state", IssueState.OPENED.value())))
                .extracting(Issue::iid).containsExactly(open.iid());
        assertThat(list(Map.of("labels", label, "state", IssueState.CLOSED.value())))
                .extracting(Issue::iid).containsExactly(closed.iid());
        assertThat(list(Map.of("labels", label, "state", IssueState.ALL.value())))
                .extracting(Issue::iid).containsExactlyInAnyOrder(open.iid(), closed.iid());
    }

    /**
     * Given an issue whose title contains a unique word
     * When issues are searched for that word
     * Then the issue is found.
     */
    @Test(description = "Search issues by a word in the title")
    public void searchByTitle() {
        String keyword = "needle" + TestData.uniqueSuffix();
        Issue target = createIssue(IssueRequest.builder().title("Find the " + keyword + " here").build());

        List<Issue> result = list(Map.of("search", keyword, "in", "title"));

        assertThat(result).extracting(Issue::iid).containsExactly(target.iid());
    }

    /**
     * Given three issues
     * When issues are listed filtered by two of their IIDs using {@code iids[]}
     * Then only those two are returned.
     */
    @Test(description = "Filter issues by a list of IIDs")
    public void filterByIids() {
        List<Long> iids = createLabelledIssues(TestData.uniqueLabel(), 3);

        List<Issue> result = list(Map.of("iids[]", List.of(iids.get(0), iids.get(2))));

        assertThat(result).extracting(Issue::iid).containsExactlyInAnyOrder(iids.get(0), iids.get(2));
    }

    /**
     * Given a label that no issue carries
     * When issues are listed with it
     * Then the API returns 200 and an empty array rather than an error.
     */
    @Test(description = "Return an empty list when nothing matches")
    public void emptyResultForUnmatchedFilter() {
        assertThat(list(Map.of("labels", TestData.uniqueLabel()))).isEmpty();
    }

    /**
     * Given three issues with a shared label
     * When they are listed by creation time ascending and descending
     * Then the two orders are exact reverses of each other and match creation order.
     */
    @Test(description = "Sort issues by creation date in both directions")
    public void sortByCreatedAt() {
        String label = TestData.uniqueLabel();
        List<Long> createdInOrder = createLabelledIssues(label, 3);

        List<Issue> asc = list(Map.of("labels", label, "order_by", "created_at", "sort", "asc"));
        List<Issue> desc = list(Map.of("labels", label, "order_by", "created_at", "sort", "desc"));

        assertThat(asc).extracting(Issue::iid).containsExactlyElementsOf(createdInOrder);
        assertThat(desc).extracting(Issue::iid).containsExactlyElementsOf(reversed(createdInOrder));
    }

    /**
     * Given three issues with a shared label
     * When they are requested two per page
     * Then page 1 holds two issues with headers pointing to page 2, and page 2 holds the last
     * issue with no next page.
     */
    @Test(description = "Paginate with per_page and page, including pagination headers")
    public void paginate() {
        String label = TestData.uniqueLabel();
        createLabelledIssues(label, 3);

        Response page1 = issues.list(projectId(), Map.of("labels", label, "per_page", 2, "page", 1));
        Response page2 = issues.list(projectId(), Map.of("labels", label, "per_page", 2, "page", 2));

        assertThat(page1.statusCode()).isEqualTo(200);
        assertThat(page1.as(Issue[].class)).hasSize(2);
        assertThat(page1.header("X-Page")).isEqualTo("1");
        assertThat(page1.header("X-Per-Page")).isEqualTo("2");
        assertThat(page1.header("X-Next-Page")).isEqualTo("2");
        assertThat(page1.header("X-Total")).isEqualTo("3");
        assertThat(page1.header("Link")).contains("rel=\"next\"");

        assertThat(page2.statusCode()).isEqualTo(200);
        assertThat(page2.as(Issue[].class)).hasSize(1);
        assertThat(page2.header("X-Next-Page")).isEmpty();
    }

    /**
     * Given a page number beyond the last page
     * When issues are listed
     * Then the API returns 200 with an empty page.
     */
    @Test(description = "Return an empty page when page is past the end")
    public void pageBeyondLastPage() {
        String label = TestData.uniqueLabel();
        createLabelledIssues(label, 1);

        assertThat(list(Map.of("labels", label, "page", 999))).isEmpty();
    }

    /**
     * Given {@code per_page} above the documented maximum of 100
     * When issues are listed
     * Then the request still succeeds and the page size is capped at 100.
     */
    @Test(description = "Cap per_page at the maximum of 100")
    public void perPageIsCappedAtMaximum() {
        Response response = issues.list(projectId(), Map.of("per_page", 1000));

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.header("X-Per-Page")).isEqualTo("100");
    }

    @DataProvider
    public Object[][] invalidListParameters() {
        return new Object[][]{
                {"state", "archived"},
                {"order_by", "colour"},
                {"sort", "sideways"},
                {"created_after", "yesterday"},
        };
    }

    /**
     * Given a list parameter with a value outside its allowed set or format
     * When issues are listed
     * Then the API rejects the request with 400 and names the parameter.
     */
    @Test(dataProvider = "invalidListParameters", description = "Reject invalid filter and sort values")
    public void rejectInvalidListParameter(String parameter, String value) {
        Response response = issues.list(projectId(), Map.of(parameter, value));

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(response.asString()).contains(parameter);
    }

    private IssueRequest labelled(String label) {
        return IssueRequest.builder().title(TestData.uniqueTitle("List")).labels(label).build();
    }

    private List<Long> createLabelledIssues(String label, int count) {
        return IntStream.range(0, count)
                .mapToObj(i -> createIssue(labelled(label)).iid())
                .toList();
    }

    private static List<Long> reversed(List<Long> values) {
        List<Long> copy = new ArrayList<>(values);
        Collections.reverse(copy);
        return copy;
    }

    private List<Issue> list(Map<String, ?> query) {
        Response response = issues.list(projectId(), query);
        assertThat(response.statusCode()).isEqualTo(200);
        return Arrays.asList(response.as(Issue[].class));
    }
}

package com.automation.gitlab.tests.security;

import com.automation.gitlab.base.BaseApiTest;
import com.automation.gitlab.client.IssuesClient;
import com.automation.gitlab.client.RequestSpecs;
import com.automation.gitlab.model.request.IssueRequest;
import com.automation.gitlab.model.response.Issue;
import io.restassured.response.Response;
import org.testng.annotations.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Authentication and authorisation checks on the issues endpoints of a private project.
 */
public class AuthenticationTests extends BaseApiTest {

    private final IssuesClient anonymous = new IssuesClient(RequestSpecs.anonymous());
    private final IssuesClient invalidToken = new IssuesClient(RequestSpecs.withToken("glpat-invalid-token-000000"));

    /**
     * Given no credentials
     * When an issue is created
     * Then the API answers 401 Unauthorized.
     */
    @Test(description = "Creating an issue without a token returns 401")
    public void createWithoutToken() {
        Response response = anonymous.create(projectId(), IssueRequest.builder().title("anonymous").build());

        assertThat(response.statusCode()).isEqualTo(401);
    }

    /**
     * Given a syntactically valid but unknown token
     * When issues are listed
     * Then the API answers 401 Unauthorized.
     */
    @Test(description = "An invalid token is rejected with 401")
    public void listWithInvalidToken() {
        Response response = invalidToken.list(projectId(), Map.of());

        assertThat(response.statusCode()).isEqualTo(401);
        assertThat(response.asString()).contains("401 Unauthorized");
    }

    /**
     * Given an existing issue in a private project
     * When it is read, updated or deleted without credentials
     * Then the API answers 404, so it does not even reveal that the project or issue exists.
     */
    @Test(description = "Anonymous access to a private project's issue reveals nothing (404)")
    public void anonymousAccessToPrivateIssue() {
        Issue issue = createIssue("Private");

        assertThat(anonymous.get(projectId(), issue.iid()).statusCode()).isEqualTo(404);
        assertThat(anonymous.list(projectId(), Map.of()).statusCode()).isEqualTo(404);
        assertThat(anonymous.update(projectId(), issue.iid(), IssueRequest.builder().title("x").build()).statusCode())
                .isIn(401, 404);
        assertThat(anonymous.delete(projectId(), issue.iid()).statusCode()).isIn(401, 404);
        assertThat(issues.get(projectId(), issue.iid()).statusCode()).isEqualTo(200);
    }
}

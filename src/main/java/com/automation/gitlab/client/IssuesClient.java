package com.automation.gitlab.client;

import com.automation.gitlab.constants.Endpoints;
import com.automation.gitlab.model.request.IssueRequest;
import com.automation.gitlab.model.response.Issue;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import static io.restassured.RestAssured.given;

/**
 * Thin wrapper around the project issues endpoints.
 *
 * <p>Methods return the raw {@link Response} so tests decide what to assert (status, headers,
 * error body). The {@code body} parameters are typed as {@link Object} so that tests can send
 * either an {@link IssueRequest} or a raw map with deliberately invalid values. Path IDs are
 * {@link Object} for the same reason (e.g. non-numeric IIDs). Every call is retried on 429.
 */
public class IssuesClient {

    private final RequestSpecification spec;

    public IssuesClient() {
        this(RequestSpecs.authenticated());
    }

    public IssuesClient(RequestSpecification spec) {
        this.spec = spec;
    }

    /** {@code POST /projects/:id/issues} */
    public Response create(Object projectId, Object body) {
        return RateLimitRetry.send(() ->
                given(spec).pathParam("projectId", projectId).body(body).post(Endpoints.ISSUES));
    }

    /** {@code GET /projects/:id/issues/:issue_iid} */
    public Response get(Object projectId, Object issueIid) {
        return RateLimitRetry.send(() ->
                given(spec).pathParams("projectId", projectId, "issueIid", issueIid).get(Endpoints.ISSUE));
    }

    /**
     * {@code GET /projects/:id/issues/:issue_iid} where {@code :id} is the project path
     * ({@code namespace/project}). GitLab requires the slash to be sent as {@code %2F}; REST Assured
     * leaves slashes in path params untouched, so the path is encoded here and auto-encoding is off.
     */
    public Response getByProjectPath(String projectPath, long issueIid) {
        String encodedPath = URLEncoder.encode(projectPath, StandardCharsets.UTF_8);
        return RateLimitRetry.send(() -> given(spec).urlEncodingEnabled(false)
                .pathParams("projectId", encodedPath, "issueIid", issueIid).get(Endpoints.ISSUE));
    }

    /** {@code GET /projects/:id/issues} with optional query parameters. */
    public Response list(Object projectId, Map<String, ?> queryParams) {
        return RateLimitRetry.send(() ->
                given(spec).pathParam("projectId", projectId).queryParams(queryParams).get(Endpoints.ISSUES));
    }

    /** {@code PUT /projects/:id/issues/:issue_iid} */
    public Response update(Object projectId, Object issueIid, Object body) {
        return RateLimitRetry.send(() ->
                given(spec).pathParams("projectId", projectId, "issueIid", issueIid).body(body).put(Endpoints.ISSUE));
    }

    /** {@code DELETE /projects/:id/issues/:issue_iid} */
    public Response delete(Object projectId, Object issueIid) {
        return RateLimitRetry.send(() ->
                given(spec).pathParams("projectId", projectId, "issueIid", issueIid).delete(Endpoints.ISSUE));
    }

    /** Creates an issue as test setup and fails fast if the API does not return 201. */
    public Issue createOrFail(Object projectId, IssueRequest body) {
        return create(projectId, body).then().statusCode(201).extract().as(Issue.class);
    }
}

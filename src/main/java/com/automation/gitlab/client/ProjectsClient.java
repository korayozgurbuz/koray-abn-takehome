package com.automation.gitlab.client;

import com.automation.gitlab.constants.Endpoints;
import com.automation.gitlab.model.response.Project;
import com.automation.gitlab.model.response.User;

import java.time.Duration;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.awaitility.Awaitility.await;

/** Project and user endpoints used to set up and tear down the test project. Retried on 429. */
public class ProjectsClient {

    /** Creates a private project in the token owner's namespace. */
    public Project createPrivateProject(String name) {
        return RateLimitRetry.send(() -> given(RequestSpecs.authenticated())
                        .body(Map.of("name", name, "visibility", "private"))
                        .post(Endpoints.PROJECTS))
                .then().statusCode(201)
                .extract().as(Project.class);
    }

    /**
     * Waits until a newly created project can be read. On gitlab.com a read right after creation
     * has been seen to answer "404 Project Not Found" (likely replication lag).
     */
    public void awaitReadable(long projectId) {
        await("project " + projectId + " to be readable after creation")
                .atMost(Duration.ofSeconds(90)) // also covers a 429 wait inside RateLimitRetry
                .pollInterval(Duration.ofMillis(500))
                .until(() -> RateLimitRetry.send(() -> given(RequestSpecs.authenticated())
                        .pathParam("projectId", projectId)
                        .get(Endpoints.PROJECT)).statusCode() == 200);
    }

    /** Deletes the project; GitLab answers 202 because deletion is asynchronous. */
    public void deleteProject(long projectId) {
        RateLimitRetry.send(() -> given(RequestSpecs.authenticated())
                        .pathParam("projectId", projectId)
                        .delete(Endpoints.PROJECT))
                .then().statusCode(202);
    }

    /** Returns the user that owns the configured token. */
    public User currentUser() {
        return RateLimitRetry.send(() -> given(RequestSpecs.authenticated())
                        .get(Endpoints.CURRENT_USER))
                .then().statusCode(200)
                .extract().as(User.class);
    }
}

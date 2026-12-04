package com.automation.gitlab.client;

import com.automation.gitlab.constants.Endpoints;
import com.automation.gitlab.model.response.Project;
import com.automation.gitlab.model.response.User;

import java.util.Map;

import static io.restassured.RestAssured.given;

/** Project and user endpoints used to set up and tear down the test sandbox. Retried on 429. */
public class ProjectsClient {

    /** Creates a private project in the token owner's namespace. */
    public Project createPrivateProject(String name) {
        return RateLimitRetry.send(() -> given(RequestSpecs.authenticated())
                        .body(Map.of("name", name, "visibility", "private"))
                        .post(Endpoints.PROJECTS))
                .then().statusCode(201)
                .extract().as(Project.class);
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

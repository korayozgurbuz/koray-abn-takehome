package com.automation.gitlab.base;

import com.automation.gitlab.client.IssuesClient;
import com.automation.gitlab.client.ProjectsClient;
import com.automation.gitlab.data.TestData;
import com.automation.gitlab.model.request.IssueRequest;
import com.automation.gitlab.model.response.Issue;
import com.automation.gitlab.model.response.Project;
import com.automation.gitlab.model.response.User;
import org.testng.annotations.AfterSuite;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.BeforeSuite;

/**
 * Parent of every test class.
 *
 * <p>Once per run it creates a private test project, so tests never touch real data and
 * every run starts from an empty issue tracker. After the suite the project (and all issues in
 * it) is scheduled for deletion. Tests that list issues isolate themselves with a unique label.
 */
public abstract class BaseApiTest {

    private static final ProjectsClient PROJECTS = new ProjectsClient();

    private static Project testProject;
    private static User currentUser;

    protected IssuesClient issues;

    @BeforeSuite(alwaysRun = true)
    public void createTestProject() {
        currentUser = PROJECTS.currentUser();
        testProject = PROJECTS.createPrivateProject("issues-api-tests-" + TestData.uniqueSuffix());
        PROJECTS.awaitReadable(testProject.id());
    }

    /** Built here rather than in a field initialiser so a missing token fails the suite setup, not class loading. */
    @BeforeClass(alwaysRun = true)
    public void createClients() {
        issues = new IssuesClient();
    }

    @AfterSuite(alwaysRun = true)
    public void deleteTestProject() {
        if (testProject != null) {
            PROJECTS.deleteProject(testProject.id());
        }
    }

    protected long projectId() {
        return testProject.id();
    }

    /** Project path ({@code namespace/project}), an alternative to the numeric ID. */
    protected String projectPath() {
        return testProject.pathWithNamespace();
    }

    protected User currentUser() {
        return currentUser;
    }

    /** Creates an issue with just a unique title. */
    protected Issue createIssue(String titlePrefix) {
        return createIssue(IssueRequest.builder().title(TestData.uniqueTitle(titlePrefix)).build());
    }

    protected Issue createIssue(IssueRequest request) {
        return issues.createOrFail(projectId(), request);
    }
}

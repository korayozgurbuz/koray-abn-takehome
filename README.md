# GitLab Issues API – Test Automation

[![API Tests](https://github.com/korayozgurbuz/koray-abn-takehome/actions/workflows/api-tests.yml/badge.svg)](https://github.com/korayozgurbuz/koray-abn-takehome/actions/workflows/api-tests.yml)

Automated backend tests for the [GitLab Issues REST API](https://docs.gitlab.com/api/issues/),
covering CRUD operations, filtering and pagination, input validation, boundary values, unusual
input and authentication.

**GitLab is the system under test; GitHub hosts the code and runs the pipeline.** The tests send
raw HTTP requests to `gitlab.com/api/v4` with REST Assured. No GitLab client library is used.

## Tech stack

| Purpose        | Tool                                    |
|----------------|-----------------------------------------|
| Language/build | Java 17, Maven                          |
| HTTP client    | REST Assured 5                          |
| Test runner    | TestNG (data providers, parallel classes) |
| Assertions     | AssertJ (incl. soft assertions)         |
| JSON mapping   | Jackson (records, snake_case)           |
| Reporting      | Allure (request/response attached to every test) |
| CI             | GitHub Actions                          |

## Running the tests

### 1. Get a GitLab token

The suite sends the token as `Authorization: Bearer <token>`, which GitLab accepts for both
**OAuth2 access tokens** and **personal access tokens**. The suite has been run with both.
Either one needs the **`api`** scope.

The suite creates its own private sandbox project on every run and schedules it for deletion at
the end (GitLab removes it after a retention period), so it never touches existing projects.

**Option A: OAuth2 access token** (authorization code flow with PKCE)

1. Register an application under **User settings → Applications**
   ([direct link](https://gitlab.com/-/user_settings/applications)): redirect URI
   `http://localhost:8765/callback`, **Confidential** unchecked (PKCE replaces the client
   secret), scope `api`. Note the *Application ID*.
2. Create a PKCE verifier and challenge, then open the authorization URL in a browser:

   ```bash
   CLIENT_ID=<application-id>
   VERIFIER=$(openssl rand -base64 48 | tr -d '=+/' | cut -c1-64)
   CHALLENGE=$(printf %s "$VERIFIER" | openssl dgst -sha256 -binary | openssl base64 | tr '+/' '-_' | tr -d '=')
   echo "https://gitlab.com/oauth/authorize?client_id=$CLIENT_ID&redirect_uri=http%3A%2F%2Flocalhost%3A8765%2Fcallback&response_type=code&scope=api&state=xyz&code_challenge=$CHALLENGE&code_challenge_method=S256"
   ```

3. After you click **Authorize**, the browser is sent to
   `http://localhost:8765/callback?code=...&state=xyz`. Nothing listens on that port, so the page
   shows an error, but the `code` is in the address bar. Exchange it for a token:

   ```bash
   curl -s -X POST https://gitlab.com/oauth/token \
     -d client_id=$CLIENT_ID -d code=<code> -d grant_type=authorization_code \
     -d redirect_uri=http://localhost:8765/callback -d code_verifier=$VERIFIER
   ```

   Use `access_token` from the response. It is valid for 2 hours; `refresh_token` can be
   exchanged for a new one (`grant_type=refresh_token`).

**Option B: personal access token** (quicker for local runs)

Open **User settings → Access tokens**
([direct link](https://gitlab.com/-/user_settings/personal_access_tokens)) and generate a
**legacy** token with the `api` scope. A fine-grained token does not work here: it can only be
scoped to projects that already exist, and the sandbox project is created at run time.

For CI, a personal access token is the practical choice because it does not expire every two
hours.

### 2. Run

Requires Java 17 or newer (`java -version`); the code is compiled for Java 17.

The token is read from the `GITLAB_TOKEN` environment variable. It is never stored in the
repository.

**Terminal**

```bash
export GITLAB_TOKEN=<your-token>
mvn verify
```

Run a single class or test:

```bash
mvn verify -Dit.test=CreateIssueTests
mvn verify -Dit.test='CreateIssueTests#rejectTitleOverMaxLength'
```

The suite calls a live API, so it runs in Maven's integration-test phase (failsafe) rather
than as unit tests: `mvn verify` runs the tests, writes the report, and only then fails the
build if a test failed.

**IntelliJ IDEA**

1. Open the project folder; IntelliJ imports it as a Maven project. Select a Java 17 SDK under
   *File → Project Structure*.
2. Provide the token in one of two ways:
   - start IntelliJ from a terminal where `GITLAB_TOKEN` is exported, so every run inherits it; or
   - add `GITLAB_TOKEN=<your-token>` under *Run → Edit Configurations → Edit configuration
     templates → TestNG → Environment variables* (applies to every new TestNG run).
3. Run any test class, method, or `src/test/resources/testng.xml` with the gutter ▶ icon.

Optionally, `GITLAB_BASE_URL` points the suite at a self-managed GitLab instance
(default `https://gitlab.com/api/v4`).

### 3. Report

Every `mvn verify` writes a self-contained Allure report to `test-reports/`, named with the
run's timestamp (UTC), including runs with failing tests. For example, after two runs:

```
test-reports/
├── Test Results 2026-12-04_19-21-57.html
└── Test Results 2026-12-04_20-05-12.html
```

Open the `Test Results <timestamp>.html` file directly in a browser; no server is needed. The
report shows each test with its description and the full HTTP request and response. The
`Authorization` header is masked.
`test-reports/` is git-ignored.

## Continuous integration

[`.github/workflows/api-tests.yml`](.github/workflows/api-tests.yml) runs the suite on every push
to `master`, on pull requests, on weekday mornings (to catch API changes without a commit) and on
demand. It publishes the results as a check run, and uploads the HTML report as a build artifact
(*Actions → run → Artifacts → Test Results <timestamp>.html*).

To use it in a fork, add the token as the repository secret `GITLAB_TOKEN` under
*Settings → Secrets and variables → Actions*.

## Project structure

```
src/main/java/com/automation/gitlab      framework: reusable, no assertions
├── config/TestConfig                    reads GITLAB_TOKEN / GITLAB_BASE_URL
├── client/
│   ├── RequestSpecs                     shared spec: JSON mapper, Allure filter, masked auth header
│   ├── IssuesClient                     one method per endpoint, returns the raw Response
│   ├── ProjectsClient                   sandbox project setup/teardown, current user
│   └── RateLimitRetry                   waits for Retry-After on HTTP 429
├── model/request/IssueRequest           builder; null fields are not sent
├── model/response/                      Issue, User, Project (Java records)
├── constants/                           endpoints and enum values (state, state_event, issue_type)
└── data/TestData                        unique names, boundary strings, injection/unicode payloads

src/test/java/com/automation/gitlab      tests
├── base/BaseApiTest                     creates the sandbox project once per run, schedules its deletion
├── tests/issues/
│   ├── CreateIssueTests                 POST
│   ├── GetIssueTests                    GET single issue
│   ├── ListIssuesTests                  GET list: filters, search, sort, pagination
│   ├── UpdateIssueTests                 PUT: fields, close/reopen, labels, flags
│   ├── DeleteIssueTests                 DELETE
│   └── IssueLifecycleTests              end-to-end create → read → update → close → reopen → delete
└── tests/security/AuthenticationTests   anonymous and invalid-token access
```

Every test has a Given/When/Then Javadoc and a TestNG `description`, which is also shown in
the report.

## Coverage

63 test cases. Data-driven cases are counted individually.

- **Create:** required title only, all optional fields, IID behaviour, custom IID and
  duplicate-IID conflict (409), missing, blank and whitespace-only titles, title length boundaries
  (1, 255, 256), unicode, emoji and RTL text, HTML/script and SQL injection payloads stored
  verbatim, label trimming and de-duplication, invalid enum and boolean values, unknown project.
- **Read:** field-by-field equality with the create response, unknown, zero, negative,
  non-numeric and fractional IIDs, access by URL-encoded project path.
- **List:** filters by label, state, search term and IIDs, empty results, ascending and
  descending sort, pagination headers (`X-Page`, `X-Next-Page`, `X-Total`, `Link`), page past
  the end, `per_page` capped at 100, invalid filter and sort values.
- **Update:** title and description, `updated_at` progression, close and reopen with
  `closed_at` and `closed_by`, idempotent close, incremental `add_labels`/`remove_labels`,
  clearing labels, confidentiality and discussion lock, empty update, invalid `state_event`,
  too-long title (original kept), unknown issue.
- **Delete:** 204 then 404 on read, removed from list results, double delete, unknown issue,
  IIDs not reused.
- **Auth:** missing token, invalid token, no information leak about private projects (reads 404,
  writes 401, the same as for a project that does not exist).

## Observations about the API

These behaviours were found while writing the tests. The tests assert them explicitly, so a
change on GitLab's side is detected.

| Input | GitLab's behaviour |
|-------|--------------------|
| `due_date: "2025-13-45"` or `"not-a-date"` | `201 Created`; the value is **silently dropped** (no due date, no error) |
| `assignee_ids: "abc"` | `201 Created`; silently ignored |
| IID `abc` | `400 Bad Request` (`issue_iid is invalid`), not `404` |
| IID `7.5` | truncated to `7`; returns issue 7 |
| Description with trailing blank lines/spaces | trailing whitespace is trimmed |
| `per_page=1000` | capped at 100 without an error |
| Anonymous request to a private project | reads `404`, writes `401`, the same as for a project that does not exist, so its existence is not revealed |
| `web_url` of an issue | now points to `/-/work_items/:iid` rather than `/-/issues/:iid` |

The first two are the most notable: a client with a typo in a date gets a successful response
and silently loses data.

## Design decisions

- **Sandbox project per run.** Tests are independent of any pre-existing data. List tests tag
  their issues with a unique label, so they stay correct while other test classes run in parallel
  against the same project.
- **Clients return raw responses.** The framework layer never asserts; each test decides what it
  checks (status, headers, body). Negative tests send raw maps so that values of the wrong type
  can be sent without weakening the typed request model.
- **Rate limiting.** gitlab.com limits free accounts to 100 API requests per minute. Instead of
  slowing every test down, a 429 response is retried after the `Retry-After` interval the server
  returns. A full run takes about 1.5 minutes.
- **Secrets.** The token only comes from the environment (a GitHub secret in CI). It is masked
  in logs and report attachments.

package com.automation.gitlab.client;

import io.restassured.response.Response;

import java.time.Duration;
import java.util.function.Supplier;

/**
 * Retries a request when GitLab answers 429 Too Many Requests.
 *
 * <p>gitlab.com limits free-plan users to 100 API requests per minute
 * ({@code ratelimit-name: burst_traffic_per_user_free_plan}), which a full suite run exceeds.
 * The response carries a {@code Retry-After} header with the seconds until the window resets;
 * we wait exactly that long and resend, so a 429 never surfaces as a test failure.
 */
final class RateLimitRetry {

    private static final int TOO_MANY_REQUESTS = 429;
    private static final int MAX_ATTEMPTS = 5;
    private static final Duration DEFAULT_WAIT = Duration.ofSeconds(60);

    private RateLimitRetry() {
    }

    static Response send(Supplier<Response> request) {
        Response response = request.get();
        for (int attempt = 1; response.statusCode() == TOO_MANY_REQUESTS && attempt < MAX_ATTEMPTS; attempt++) {
            sleep(retryAfter(response));
            response = request.get();
        }
        return response;
    }

    private static Duration retryAfter(Response response) {
        String header = response.header("Retry-After");
        try {
            return header == null ? DEFAULT_WAIT : Duration.ofSeconds(Long.parseLong(header.trim()) + 1);
        } catch (NumberFormatException e) {
            return DEFAULT_WAIT;
        }
    }

    private static void sleep(Duration duration) {
        try {
            Thread.sleep(duration.toMillis());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting for the rate limit to reset", e);
        }
    }
}

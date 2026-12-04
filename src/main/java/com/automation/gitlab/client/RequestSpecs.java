package com.automation.gitlab.client;

import com.automation.gitlab.config.TestConfig;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import io.qameta.allure.restassured.AllureRestAssured;
import io.restassured.builder.RequestSpecBuilder;
import io.restassured.config.LogConfig;
import io.restassured.config.ObjectMapperConfig;
import io.restassured.config.RestAssuredConfig;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;

/**
 * Factory for the request specifications shared by every API client.
 *
 * <p>All specs use the same JSON mapper (snake_case, unknown fields ignored) and attach each
 * request/response to the Allure report. The {@code Authorization} header is blacklisted so the
 * token never shows up in logs or report attachments.
 */
public final class RequestSpecs {

    private static final String AUTHORIZATION = "Authorization";

    static final ObjectMapper MAPPER = JsonMapper.builder()
            .propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
            .addModule(new JavaTimeModule())
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .build();

    private static final RestAssuredConfig CONFIG = RestAssuredConfig.config()
            .objectMapperConfig(new ObjectMapperConfig().jackson2ObjectMapperFactory((type, charset) -> MAPPER))
            .logConfig(LogConfig.logConfig().blacklistHeader(AUTHORIZATION));

    private RequestSpecs() {
    }

    /** Spec authenticated with the configured token. */
    public static RequestSpecification authenticated() {
        return withToken(TestConfig.token());
    }

    /** Spec authenticated with an arbitrary token (used for negative auth tests). */
    public static RequestSpecification withToken(String token) {
        return builder().addHeader(AUTHORIZATION, "Bearer " + token).build();
    }

    /** Spec without any credentials. */
    public static RequestSpecification anonymous() {
        return builder().build();
    }

    private static RequestSpecBuilder builder() {
        return new RequestSpecBuilder()
                .setBaseUri(TestConfig.baseUrl())
                .setConfig(CONFIG)
                .setContentType(ContentType.JSON)
                .setAccept(ContentType.JSON)
                .addFilter(new AllureRestAssured());
    }
}

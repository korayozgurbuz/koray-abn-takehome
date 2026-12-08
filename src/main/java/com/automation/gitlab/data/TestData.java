package com.automation.gitlab.data;

import java.util.UUID;

/** Generators and well-known payloads for test input. */
public final class TestData {

    /** GitLab's limit for issue titles. */
    public static final int TITLE_MAX_LENGTH = 255;

    public static final String UNICODE_TITLE = "Ünïcödé 测试 テスト 🚀🐞 — ✓";
    public static final String RTL_TITLE = "مرحبا بالعالم שלום עולם";
    public static final String HTML_INJECTION_TITLE = "<script>alert('xss')</script><img src=x onerror=alert(1)>";
    public static final String SQL_INJECTION_TITLE = "'; DROP TABLE issues; -- \" OR 1=1";
    public static final String MARKDOWN_DESCRIPTION = """
            # Heading
            - [ ] task item
            **bold** _italic_ `code`
            ```java
            System.out.println("hi");
            ```\
            """;

    private TestData() {
    }

    /** Short random suffix that keeps titles and labels unique across runs. */
    public static String uniqueSuffix() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    public static String uniqueTitle(String prefix) {
        return prefix + " " + uniqueSuffix();
    }

    /** Unique label so that list filters only see the issues created by the current test. */
    public static String uniqueLabel() {
        return "test-" + uniqueSuffix();
    }

    public static String stringOfLength(int length) {
        return "a".repeat(length);
    }
}

package com.ifengine.engine.adapter.rest;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ifengine.engine.adapter.EnvResolver;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class RestTargetAdapterTest {

    private final RestTargetAdapter adapter = new RestTargetAdapter(
            new RestBodyBuilder(), new ObjectMapper(), new EnvResolver(new MockEnvironment()));

    @Test
    void mask_form_시크릿필드는_가려지고_값은_제거된다() {
        String body = "clientId=abc&clientSecret=xxxSecretValue&title=연차신청서";
        String masked = adapter.mask(body);

        assertThat(masked).contains("clientSecret=****");
        assertThat(masked).doesNotContain("xxxSecretValue");
        assertThat(masked).contains("clientId=abc");
        assertThat(masked).contains("title=연차신청서");
    }

    @Test
    void mask_json_시크릿필드는_가려지고_값은_제거된다() {
        String body = "{\"clientId\":\"abc\",\"token\":\"xxxTokenValue\",\"title\":\"공지\"}";
        String masked = adapter.mask(body);

        assertThat(masked).contains("\"token\":\"****\"");
        assertThat(masked).doesNotContain("xxxTokenValue");
        assertThat(masked).contains("\"clientId\":\"abc\"");
        assertThat(masked).contains("\"title\":\"공지\"");
    }

    @Test
    void mask_headers_비밀필드만_가려진다() {
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Authorization", "Bearer xxx");
        headers.put("clientId", "abc");

        Map<String, String> masked = adapter.mask(headers);

        assertThat(masked.get("Authorization")).isEqualTo("****");
        assertThat(masked.get("clientId")).isEqualTo("abc");
    }
}

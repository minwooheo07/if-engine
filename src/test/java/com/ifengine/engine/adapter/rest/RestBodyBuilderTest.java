package com.ifengine.engine.adapter.rest;

import org.junit.jupiter.api.Test;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class RestBodyBuilderTest {

    private final RestBodyBuilder builder = new RestBodyBuilder();

    @Test
    void null값필드는_제외된다() {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("a", "1");
        params.put("b", null);
        String body = builder.toFormUrlEncoded(params, "UTF-8");
        assertThat(body).isEqualTo("a=1");
    }

    @Test
    void 한글공백은_플러스로_인코딩된다() {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("title", "연차 신청서");
        String body = builder.toFormUrlEncoded(params, "UTF-8");
        assertThat(body).contains("+");
        assertThat(body).doesNotContain(" ");
    }

    @Test
    void 특수문자는_이스케이프된다() {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("q", "a&b=c");
        String body = builder.toFormUrlEncoded(params, "UTF-8");
        assertThat(body).isEqualTo("q=a%26b%3Dc");
    }

    @Test
    void 왕복디코딩하면_원문이_복원된다() throws Exception {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("title", "연차 신청서 - 홍길동 & 특수문자=테스트");
        String body = builder.toFormUrlEncoded(params, "UTF-8");
        String encodedValue = body.substring(body.indexOf('=') + 1);
        String decoded = URLDecoder.decode(encodedValue, StandardCharsets.UTF_8);
        assertThat(decoded).isEqualTo("연차 신청서 - 홍길동 & 특수문자=테스트");
    }

    @Test
    void mergeParams_우선순위는_row가_최종() {
        Map<String, Object> constParams = Map.of("productName", "IFEngine");
        Map<String, Object> authFields = Map.of("clientId", "C1");
        Map<String, Object> row = Map.of("productName", "OVERRIDE");

        Map<String, Object> merged = builder.mergeParams(constParams, authFields, row);

        assertThat(merged).containsEntry("productName", "OVERRIDE");
        assertThat(merged).containsEntry("clientId", "C1");
    }
}

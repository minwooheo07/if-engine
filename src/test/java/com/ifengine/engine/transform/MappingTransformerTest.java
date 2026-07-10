package com.ifengine.engine.transform;

import com.ifengine.domain.IfMapping;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class MappingTransformerTest {

    private final MappingTransformer transformer = new MappingTransformer();

    private IfMapping mapping(String srcField, String tgtField, String rule) {
        IfMapping m = new IfMapping();
        m.setSrcField(srcField);
        m.setTgtField(tgtField);
        m.setTransformRule(rule);
        return m;
    }

    @Test
    void passthrough_규칙없으면_값그대로() {
        Map<String, Object> out = transformer.apply(
                List.of(mapping("SRC_COL", "TGT_COL", null)),
                Map.of("SRC_COL", "VALUE1"));

        assertThat(out).containsEntry("TGT_COL", "VALUE1");
    }

    @Test
    void const_고정값을_반환한다() {
        Map<String, Object> out = transformer.apply(
                List.of(mapping(null, "TGT_COL", "CONST:BILL")),
                Map.of());

        assertThat(out).containsEntry("TGT_COL", "BILL");
    }

    @Test
    void default_소스값이_null이면_기본값() {
        Map<String, Object> src = new java.util.HashMap<>();
        src.put("SRC_COL", null);
        Map<String, Object> out = transformer.apply(
                List.of(mapping("SRC_COL", "TGT_COL", "DEFAULT:00")),
                src);

        assertThat(out).containsEntry("TGT_COL", "00");
    }

    @Test
    void default_소스값이_있으면_값유지() {
        Map<String, Object> out = transformer.apply(
                List.of(mapping("SRC_COL", "TGT_COL", "DEFAULT:00")),
                Map.of("SRC_COL", "99"));

        assertThat(out).containsEntry("TGT_COL", "99");
    }

    @Test
    void datefmt_날짜포맷을_변환한다() {
        Map<String, Object> out = transformer.apply(
                List.of(mapping("SRC_COL", "TGT_COL", "DATEFMT:yyyyMMdd>yyyy-MM-dd")),
                Map.of("SRC_COL", "20260701"));

        assertThat(out).containsEntry("TGT_COL", "2026-07-01");
    }

    @Test
    void datefmt_소스값이_null이면_null() {
        Map<String, Object> src = new java.util.HashMap<>();
        src.put("SRC_COL", null);
        Map<String, Object> out = transformer.apply(
                List.of(mapping("SRC_COL", "TGT_COL", "DATEFMT:yyyyMMdd>yyyy-MM-dd")),
                src);

        assertThat(out).containsEntry("TGT_COL", null);
    }
}

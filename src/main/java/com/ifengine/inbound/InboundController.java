package com.ifengine.inbound;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ifengine.domain.IfMaster;
import com.ifengine.engine.InterfaceExecutor;
import com.ifengine.engine.adapter.EnvResolver;
import com.ifengine.repository.IfMasterRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 인바운드(웹훅) 수신 엔드포인트. 타 시스템이 이벤트 발생 시 직접 이 API를 호출한다.
 * IF_MASTER.SRC_TYPE='INBOUND'인 인터페이스만 이 경로로 처리 가능.
 *
 * SRC_CONFIG 예시(API Key 인증):
 * { "apiKey": "${VENDOR_WEBHOOK_KEY}" }
 * 헤더 X-API-Key 값과 비교. SRC_CONFIG에 apiKey가 없으면 인증 생략(내부망 전용 등).
 */
@RestController
@RequestMapping("/api/inbound")
@RequiredArgsConstructor
public class InboundController {

    private final IfMasterRepository masterRepo;
    private final InterfaceExecutor executor;
    private final EnvResolver envResolver;
    private final ObjectMapper om;

    @PostMapping("/{ifId}")
    public ResponseEntity<Map<String, Object>> receive(@PathVariable String ifId,
            @RequestHeader(value = "X-API-Key", required = false) String apiKey,
            @RequestBody Map<String, Object> payload) {

        IfMaster m = masterRepo.findById(ifId)
                .orElseThrow(() -> new IllegalArgumentException("인터페이스 없음: " + ifId));

        String expectedKey = requiredApiKey(m.getSrcConfig());
        if (expectedKey != null && !expectedKey.equals(apiKey)) {
            return ResponseEntity.status(401).body(Map.of("result", "UNAUTHORIZED"));
        }

        return ResponseEntity.ok(executor.receiveInbound(ifId, payload));
    }

    /** SRC_CONFIG의 apiKey 필드를 ${ENV} 치환하여 반환. 필드 없으면 null(인증 생략). */
    private String requiredApiKey(String srcConfig) {
        try {
            JsonNode cfg = om.readTree(srcConfig == null || srcConfig.isBlank() ? "{}" : srcConfig);
            if (!cfg.hasNonNull("apiKey")) return null;
            return envResolver.resolve(cfg.get("apiKey").asText());
        } catch (Exception e) {
            throw new IllegalStateException("SRC_CONFIG 파싱 실패: " + e.getMessage(), e);
        }
    }
}

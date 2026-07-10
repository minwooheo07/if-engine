package com.ifengine.admin;

import com.ifengine.domain.IfMapping;
import com.ifengine.domain.IfMaster;
import com.ifengine.engine.scheduler.JobRegistrar;
import com.ifengine.repository.IfMappingRepository;
import com.ifengine.repository.IfMasterRepository;
import lombok.RequiredArgsConstructor;
import org.quartz.SchedulerException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 인터페이스 정의(IF_MASTER + IF_MAPPING) 등록/수정/삭제 API.
 * 업체에서 받은 인터페이스 명세서를 코드 수정 없이 여기서 등록해 바로 스케줄에 반영한다.
 */
@RestController
@RequestMapping("/api/admin/interfaces")
@RequiredArgsConstructor
public class AdminInterfaceController {

    private final IfMasterRepository masterRepo;
    private final IfMappingRepository mappingRepo;
    private final JobRegistrar registrar;

    /** 단건 상세 조회 (마스터 + 매핑 전체) */
    @GetMapping("/{ifId}")
    public InterfaceDefinition detail(@PathVariable String ifId) {
        IfMaster master = masterRepo.findById(ifId)
                .orElseThrow(() -> new IllegalArgumentException("인터페이스 없음: " + ifId));
        List<IfMapping> mappings = mappingRepo.findByIfIdOrderBySortOrder(ifId);
        return new InterfaceDefinition(master, mappings);
    }

    /** 신규 등록 또는 전체 수정 (마스터 upsert + 매핑 전량 교체) 후 스케줄 재적재 */
    @PostMapping
    @Transactional
    public Map<String, Object> save(@RequestBody InterfaceDefinition def) throws SchedulerException {
        IfMaster master = def.master();
        if (master.getIfId() == null || master.getIfId().isBlank()) {
            throw new IllegalArgumentException("IF_ID는 필수입니다");
        }
        masterRepo.save(master);

        mappingRepo.deleteByIfId(master.getIfId());
        List<IfMapping> mappings = def.mappings() == null ? List.of() : def.mappings();
        int sort = 0;
        for (IfMapping mp : mappings) {
            mp.setMappingId(null);
            mp.setIfId(master.getIfId());
            if (mp.getSortOrder() == null) mp.setSortOrder(sort);
            sort++;
        }
        mappingRepo.saveAll(mappings);

        int registered = registrar.reload();
        return Map.of("ifId", master.getIfId(), "mappingCount", mappings.size(), "scheduledJobs", registered);
    }

    /** 삭제 후 스케줄 재적재 */
    @DeleteMapping("/{ifId}")
    @Transactional
    public Map<String, Object> delete(@PathVariable String ifId) throws SchedulerException {
        mappingRepo.deleteByIfId(ifId);
        masterRepo.deleteById(ifId);
        int registered = registrar.reload();
        return Map.of("deleted", ifId, "scheduledJobs", registered);
    }

    public record InterfaceDefinition(IfMaster master, List<IfMapping> mappings) {}
}

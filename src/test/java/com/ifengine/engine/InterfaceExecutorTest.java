package com.ifengine.engine;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ifengine.domain.IfLog;
import com.ifengine.domain.IfMaster;
import com.ifengine.engine.adapter.AdapterFactory;
import com.ifengine.engine.adapter.SourceAdapter;
import com.ifengine.engine.adapter.TargetAdapter;
import com.ifengine.engine.transform.MappingTransformer;
import com.ifengine.notify.NotifyService;
import com.ifengine.repository.IfLogRepository;
import com.ifengine.repository.IfMappingRepository;
import com.ifengine.repository.IfMasterRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class InterfaceExecutorTest {

    private final InterfaceExecutor executor = new InterfaceExecutor(
            mock(IfMasterRepository.class), mock(IfMappingRepository.class), mock(IfLogRepository.class),
            mock(AdapterFactory.class), new MappingTransformer(), mock(NotifyService.class), new ObjectMapper());

    private Map<String, Object> row(String col, Object val) {
        Map<String, Object> m = new HashMap<>();
        m.put(col, val);
        return m;
    }

    @Test
    void buildKey_단일키() {
        assertThat(executor.buildKey("BILL_NO", row("BILL_NO", "B001"))).isEqualTo("B001");
    }

    @Test
    void buildKey_복합키() {
        Map<String, Object> row = new HashMap<>();
        row.put("BILL_NO", "B001");
        row.put("AMT", "100");
        assertThat(executor.buildKey("BILL_NO,AMT", row)).isEqualTo("B001|100");
    }

    @Test
    void buildKey_dupKeyCols_null이면_null() {
        assertThat(executor.buildKey(null, row("BILL_NO", "B001"))).isNull();
    }

    @Test
    void buildKey_dupKeyCols_blank이면_null() {
        assertThat(executor.buildKey("  ", row("BILL_NO", "B001"))).isNull();
    }

    @Test
    void caseInsensitive_대소문자_무시하고_접근가능() {
        Map<String, Object> src = executor.caseInsensitive(row("bill_no", "B001"));
        assertThat(src.get("BILL_NO")).isEqualTo("B001");
        assertThat(src.get("Bill_No")).isEqualTo("B001");
    }

    @Test
    void execute_동일키_성공이력있으면_2회차_SKIP() {
        IfMasterRepository masterRepo = mock(IfMasterRepository.class);
        IfMappingRepository mappingRepo = mock(IfMappingRepository.class);
        IfLogRepository logRepo = mock(IfLogRepository.class);
        AdapterFactory adapters = mock(AdapterFactory.class);
        SourceAdapter src = mock(SourceAdapter.class);
        TargetAdapter tgt = mock(TargetAdapter.class);
        NotifyService notify = mock(NotifyService.class);

        IfMaster m = new IfMaster();
        m.setIfId("IF1");
        m.setUseYn("Y");
        m.setSrcType("DB");
        m.setTgtType("DB");
        m.setSrcConfig("{}");
        m.setTgtConfig("{}");
        m.setDupKeyCols("BILL_NO");

        when(masterRepo.findById("IF1")).thenReturn(Optional.of(m));
        when(mappingRepo.findByIfIdOrderBySortOrder("IF1")).thenReturn(List.of());
        when(adapters.source("DB")).thenReturn(src);
        when(adapters.target("DB")).thenReturn(tgt);
        when(src.collect(any())).thenReturn(List.of(row("BILL_NO", "B001")));
        when(logRepo.existsByIfIdAndRecKeyAndStatus("IF1", "B001", "SUCCESS")).thenReturn(true);
        when(logRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        InterfaceExecutor exec = new InterfaceExecutor(masterRepo, mappingRepo, logRepo,
                adapters, new MappingTransformer(), notify, new ObjectMapper());

        ExecResult result = exec.execute("IF1", "MANUAL");

        assertThat(result.skip()).isEqualTo(1);
        assertThat(result.success()).isEqualTo(0);
        verify(tgt, never()).sendOne(any(), any());

        ArgumentCaptor<IfLog> captor = ArgumentCaptor.forClass(IfLog.class);
        verify(logRepo).save(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo("SKIP");
    }

    private InterfaceExecutor newExecutorWith(IfMasterRepository masterRepo, IfMappingRepository mappingRepo,
            IfLogRepository logRepo, AdapterFactory adapters) {
        when(logRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        return new InterfaceExecutor(masterRepo, mappingRepo, logRepo,
                adapters, new MappingTransformer(), mock(NotifyService.class), new ObjectMapper());
    }

    private IfMaster inboundMaster(String tgtType) {
        IfMaster m = new IfMaster();
        m.setIfId("IF_IN");
        m.setUseYn("Y");
        m.setSrcType("INBOUND");
        m.setTgtType(tgtType);
        m.setTgtConfig("{}");
        m.setDupKeyCols("REQ_NO");
        return m;
    }

    @Test
    void receiveInbound_성공시_타겟으로_전송하고_SUCCESS_로그() {
        IfMasterRepository masterRepo = mock(IfMasterRepository.class);
        IfMappingRepository mappingRepo = mock(IfMappingRepository.class);
        IfLogRepository logRepo = mock(IfLogRepository.class);
        AdapterFactory adapters = mock(AdapterFactory.class);
        TargetAdapter tgt = mock(TargetAdapter.class);

        IfMaster m = inboundMaster("DB");
        when(masterRepo.findById("IF_IN")).thenReturn(Optional.of(m));
        when(mappingRepo.findByIfIdOrderBySortOrder("IF_IN")).thenReturn(List.of());
        when(adapters.target("DB")).thenReturn(tgt);
        when(logRepo.existsByIfIdAndRecKeyAndStatus(any(), any(), any())).thenReturn(false);

        InterfaceExecutor exec = newExecutorWith(masterRepo, mappingRepo, logRepo, adapters);

        Map<String, Object> result = exec.receiveInbound("IF_IN", row("REQ_NO", "R1"));

        assertThat(result.get("result")).isEqualTo("SUCCESS");
        verify(tgt).sendOne(any(), any());
    }

    @Test
    void receiveInbound_동일키_성공이력있으면_SKIP() {
        IfMasterRepository masterRepo = mock(IfMasterRepository.class);
        IfMappingRepository mappingRepo = mock(IfMappingRepository.class);
        IfLogRepository logRepo = mock(IfLogRepository.class);
        AdapterFactory adapters = mock(AdapterFactory.class);
        TargetAdapter tgt = mock(TargetAdapter.class);

        IfMaster m = inboundMaster("DB");
        when(masterRepo.findById("IF_IN")).thenReturn(Optional.of(m));
        when(mappingRepo.findByIfIdOrderBySortOrder("IF_IN")).thenReturn(List.of());
        when(adapters.target("DB")).thenReturn(tgt);
        when(logRepo.existsByIfIdAndRecKeyAndStatus("IF_IN", "R1", "SUCCESS")).thenReturn(true);

        InterfaceExecutor exec = newExecutorWith(masterRepo, mappingRepo, logRepo, adapters);

        Map<String, Object> result = exec.receiveInbound("IF_IN", row("REQ_NO", "R1"));

        assertThat(result.get("result")).isEqualTo("SKIP");
        verify(tgt, never()).sendOne(any(), any());
    }

    @Test
    void receiveInbound_INBOUND_타입아니면_예외() {
        IfMasterRepository masterRepo = mock(IfMasterRepository.class);
        IfMappingRepository mappingRepo = mock(IfMappingRepository.class);
        IfLogRepository logRepo = mock(IfLogRepository.class);
        AdapterFactory adapters = mock(AdapterFactory.class);

        IfMaster m = inboundMaster("DB");
        m.setSrcType("DB");
        when(masterRepo.findById("IF_IN")).thenReturn(Optional.of(m));

        InterfaceExecutor exec = newExecutorWith(masterRepo, mappingRepo, logRepo, adapters);

        org.junit.jupiter.api.Assertions.assertThrows(IllegalStateException.class,
                () -> exec.receiveInbound("IF_IN", row("REQ_NO", "R1")));
    }
}

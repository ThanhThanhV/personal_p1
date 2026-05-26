package com.xdp.erp.accounting.new_feature.api;

import com.xdp.erp.accounting.new_feature.dto.filter.TreasuryRepaymentScheduleFilter;
import com.xdp.erp.accounting.new_feature.dto.response.TreasuryRepaymentScheduleGenerateResponse;
import com.xdp.erp.accounting.new_feature.service.TreasuryRepaymentScheduleService;
import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.policy.utils.Permission;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/treasury-repayment-schedule")
@RequiredArgsConstructor
@Tag(name = "Treasury Repayment Schedule", description = "Treasury Repayment Schedule Api")
public class TreasuryRepaymentScheduleApi {

    private final TreasuryRepaymentScheduleService treasuryRepaymentScheduleService;

    @PostMapping("/{id}/generate")
    @ActionMapping(action = Permission.CREATE)
    public ResponseEntity<?> generate(@PathVariable("id") Long id) {
        try {
            TreasuryRepaymentScheduleGenerateResponse result = treasuryRepaymentScheduleService.generate(id);
            return ResponseUtils.handlerSuccess(result);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/search")
    @ActionMapping(action = Permission.VIEW)
    public ResponseEntity<?> search(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @RequestBody TreasuryRepaymentScheduleFilter filter,
            Pageable pageable) {
        try {
            filter.setCid(cid);
            filter.setUid(uid);
            Page<Map<String, Object>> results = treasuryRepaymentScheduleService.search(filter, pageable);
            return ResponseUtils.handlerSuccess(results);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }
}

package com.xdp.erp.accounting.new_feature.api;

import com.xdp.erp.accounting.new_feature.dto.CommonErrorLogDTO;
import com.xdp.erp.accounting.new_feature.dto.TreasuryForecastDTO;
import com.xdp.erp.accounting.new_feature.dto.TreasuryTransactionDTO;
import com.xdp.erp.accounting.new_feature.dto.filter.TreasuryForecastFilter;
import com.xdp.erp.accounting.new_feature.dto.request.TreasuryForecastRequest;
import com.xdp.erp.accounting.new_feature.dto.response.TreasuryForecastPeriodResponse;
import com.xdp.erp.accounting.new_feature.dto.response.TreasuryRepaymentScheduleGenerateResponse;
import com.xdp.erp.accounting.new_feature.service.TreasuryForecastService;
import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.policy.utils.Permission;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;


@RestController
@RequestMapping("/treasury-forecast")
@RequiredArgsConstructor
@Tag(name = "Treasury Forecast", description = "Treasury Forecast Api")
public class TreasuryForecastApi {

    private final TreasuryForecastService treasuryForecastService;

    @PostMapping("/{id}/generate")
    @ActionMapping(action = Permission.CREATE)
    public ResponseEntity<?> generate(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @PathVariable("id") Long id) {
        try {
            TreasuryRepaymentScheduleGenerateResponse result = treasuryForecastService.generate(cid, uid, id);
            return ResponseUtils.handlerSuccess(result);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/{id}/regenerate")
    @ActionMapping(action = Permission.CREATE)
    public ResponseEntity<?> reGenerate(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @PathVariable("id") Long id) {
        try {
            TreasuryRepaymentScheduleGenerateResponse result = treasuryForecastService.reGenerate(cid, uid, id);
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
            @RequestBody TreasuryForecastFilter filter,
            Pageable pageable) {
        try {
            filter.setCid(cid);
            filter.setUid(uid);
            Page<TreasuryForecastDTO> results = treasuryForecastService.search(filter, pageable);
            return ResponseUtils.handlerSuccess(results);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/create-transaction")
    @ActionMapping(action = Permission.CREATE)
    public ResponseEntity<?> createTransaction(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @RequestBody List<Long> ids) {
        try {
            List<TreasuryTransactionDTO> result = treasuryForecastService.createTreasuryTransactions(cid, uid, ids);
            return ResponseUtils.handlerSuccess(result);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/create-transaction-batch")
    @ActionMapping(action = Permission.CREATE)
    public ResponseEntity<?> createTransactionBatch(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @RequestBody List<Long> ids) {
        try {
            treasuryForecastService.processCreateMultiTransaction(cid, uid, ids);
            return ResponseUtils.handlerSuccess();
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/create-transaction-err-log")
    @ActionMapping(action = Permission.CREATE)
    public ResponseEntity<?> createTransactionBatchErrLog(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @RequestBody Long referenceId) {
        try {
            CommonErrorLogDTO result = treasuryForecastService.getErrLogByForecastId(cid, referenceId);
            return ResponseUtils.handlerSuccess(result);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/get-by-profile")
    @ActionMapping(action = Permission.VIEW)
    public ResponseEntity<?> getByProfile(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @RequestBody TreasuryForecastRequest request
    ) {
        try {
            List<TreasuryForecastDTO> result = treasuryForecastService.getByProfileIds(cid, uid, request);
            return ResponseUtils.handlerSuccess(result);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/get-period-by-profile")
    @ActionMapping(action = Permission.VIEW)
    public ResponseEntity<?> getByPeriodProfile(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @RequestBody TreasuryForecastRequest request
    ) {
        try {
            List<TreasuryForecastPeriodResponse> result = treasuryForecastService
                    .getPeriodByProfileIds(cid, uid, request);
            return ResponseUtils.handlerSuccess(result);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

}

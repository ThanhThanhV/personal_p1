package com.xdp.erp.accounting.new_feature.api;

import com.xdp.erp.accounting.new_feature.dto.EContractBalanceDTO;
import com.xdp.erp.accounting.new_feature.dto.TreasuryProfileDTO;
import com.xdp.erp.accounting.new_feature.dto.TreasuryProfileHistoryDTO;
import com.xdp.erp.accounting.new_feature.dto.TreasuryProfileReportDTO;
import com.xdp.erp.accounting.new_feature.dto.filter.TreasuryProfileFilter;
import com.xdp.erp.accounting.new_feature.dto.filter.TreasuryProfileHistoryFilter;
import com.xdp.erp.accounting.new_feature.dto.request.TreasuryProfileReportRequest;
import com.xdp.erp.accounting.new_feature.service.TreasuryProfileService;
import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.policy.utils.Permission;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;
import java.util.Set;


@RestController
@RequestMapping("/treasury-profile")
@RequiredArgsConstructor
@Tag(name = "Treasury Profile", description = "Treasury Profile Api")
public class TreasuryProfileApi {

    private final TreasuryProfileService treasuryProfileService;

    @PostMapping("/create")
    @ActionMapping(action = Permission.CREATE)
    public ResponseEntity<?> create(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @Valid @RequestBody TreasuryProfileDTO headerDTO
    ) {
        try {
            TreasuryProfileDTO result = treasuryProfileService.create(cid, uid, headerDTO);
            return ResponseUtils.handlerSuccess(result);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PutMapping("/update")
    @ActionMapping(action = Permission.UPDATE)
    public ResponseEntity<?> update(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @Valid @RequestBody TreasuryProfileDTO headerDTO
    ) {
        try {
            TreasuryProfileDTO result = treasuryProfileService.update(cid, uid, headerDTO);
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
            @RequestBody TreasuryProfileFilter filter,
            Pageable pageable) {
        try {
            filter.setCid(cid);
            filter.setUid(uid);
            Page<Map<String, Object>> results = treasuryProfileService.search(filter, pageable);
            return ResponseUtils.handlerSuccess(results);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/detail/{id}")
    @ActionMapping(action = Permission.VIEW)
    public ResponseEntity<?> getDetail(@RequestHeader(name = "cid") Long cid,
                                       @RequestHeader(name = "uid") String uid,
                                       @PathVariable("id") Long id) {
        try {
            TreasuryProfileDTO result = treasuryProfileService.getDetail(id, cid);
            return ResponseUtils.handlerSuccess(result);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/contract-balance/{id}")
    @ActionMapping(action = Permission.VIEW)
    public ResponseEntity<?> getContractBalanceDetail(@RequestHeader(name = "cid") Long cid,
                                       @RequestHeader(name = "uid") String uid,
                                       @PathVariable("id") Long id) {
        try {
            EContractBalanceDTO result = treasuryProfileService.getByContractId(cid, uid, id);
            return ResponseUtils.handlerSuccess(result);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    /**
     * HSV còn hiệu lực gắn hợp đồng + số đã giải ngân thực tế (bản tệ). contract-service gọi để dựng tab
     * "Hợp đồng tín dụng" — không đọc chéo schema kế toán.
     */
    @GetMapping("/by-contract/{contractId}")
    @ActionMapping(action = Permission.VIEW)
    public ResponseEntity<?> getLoanProfilesByContract(@RequestHeader(name = "cid") Long cid,
                                                       @RequestHeader(name = "uid") String uid,
                                                       @PathVariable("contractId") Long contractId) {
        try {
            return ResponseUtils.handlerSuccess(treasuryProfileService.getLoanProfilesByContract(cid, contractId));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/history/detail/{id}")
    @ActionMapping(action = Permission.VIEW)
    public ResponseEntity<?> getDetailHistory(@PathVariable("id") Long id) {
        try {
            TreasuryProfileHistoryDTO result = treasuryProfileService.getDetailHistory(id);
            return ResponseUtils.handlerSuccess(result);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @DeleteMapping("{id}")
    @ActionMapping(action = Permission.DELETE)
    public ResponseEntity<?> deleteById(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @Parameter(description = "Path Variable") @PathVariable(value = "id") Long id) {
        try {
            return ResponseUtils.handlerSuccess(treasuryProfileService.delete(cid, uid, id));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PutMapping("/send-request/{id}/{state}")
    @ActionMapping(action = Permission.UPDATE)
    public ResponseEntity<?> sendRequest(@RequestHeader(name = "cid") Long cid,
                                         @RequestHeader(name = "uid") String uid,
                                         @RequestHeader(value = "Accept-Language",defaultValue = "") String locale,
                                         @PathVariable("id") Long id,
                                         @PathVariable("state") Integer state,
                                         @RequestParam(value = "include",defaultValue = "") Set<String> include,
                                         @RequestBody TreasuryProfileDTO req) {
        try {
            req.setLocale(locale);
            return ResponseUtils.handlerSuccess(treasuryProfileService.sendRequest(cid, id, uid, state));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/finish-request")
    @ActionMapping(action = Permission.UPDATE)
    protected ResponseEntity<?> finishRequest(@RequestHeader(name = "cid") Long cid
            , @RequestHeader(name = "uid") String uid
            , @RequestParam(value = "state") int state
            , @RequestBody Map<String, Object> data) {
        try {
            treasuryProfileService.finishRequest(cid,uid,data,state);
            return ResponseUtils.handlerSuccess();
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/count-task")
    protected ResponseEntity<?> countTask(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid
    ) {
        try {
            return ResponseUtils.handlerSuccess(treasuryProfileService.countTask(RequestContext.of(cid, uid)));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/history")
    @ActionMapping(action = Permission.VIEW)
    public ResponseEntity<?> search(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @RequestBody TreasuryProfileHistoryFilter filter,
            Pageable pageable) {
        try {
            Page<TreasuryProfileHistoryDTO> results = treasuryProfileService.searchHistory(filter, cid, uid, pageable);
            return ResponseUtils.handlerSuccess(results);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/summary-report")
    @ActionMapping(action = Permission.VIEW)
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key",
            schema = @Schema(implementation = String.class))
    ResponseEntity<?> exportData(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @Parameter(description = "Param File") @RequestPart(value = "file", required = false) MultipartFile file,
            @Parameter(description = "Param Json Data") @RequestPart(value = "jsonData") String jsonData) {
        try {
            return treasuryProfileService.exportReportTreasuryProfile(cid, file, jsonData);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/summary")
    @ActionMapping(action = Permission.VIEW)
    public ResponseEntity<?> summary(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @RequestBody TreasuryProfileReportRequest filter,
            Pageable pageable) {
        try {

            Page<TreasuryProfileReportDTO> results = treasuryProfileService.summary(filter, cid, pageable);
            return ResponseUtils.handlerSuccess(results);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

}

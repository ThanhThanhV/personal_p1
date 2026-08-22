package com.xdp.erp.accounting.new_feature.api;

import com.xdp.erp.accounting.new_feature.dto.TreasuryHeaderDTO;
import com.xdp.erp.accounting.new_feature.service.TreasuryHeaderService;
import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.policy.utils.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.Set;

import static com.xdp.erp.accounting.utils.SqlUtil.processSearchString;

@RestController
@RequestMapping("/treasury-header")
@RequiredArgsConstructor
@Tag(name = "Treasury Header", description = "Treasury Header Api")
public class TreasuryHeaderApi {

    private final TreasuryHeaderService treasuryHeaderService;

    @PostMapping("/create")
    public ResponseEntity<?> create(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @RequestBody TreasuryHeaderDTO headerDTO
    ) {
        try {
            TreasuryHeaderDTO result = treasuryHeaderService.create(cid, uid, headerDTO);
            return ResponseUtils.handlerSuccess(result);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PutMapping("/update")
    public ResponseEntity<?> update(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @RequestBody TreasuryHeaderDTO headerDTO
    ) {
        try {
            TreasuryHeaderDTO result = treasuryHeaderService.update(cid, uid, headerDTO);
            return ResponseUtils.handlerSuccess(result);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/detail/{id}")
    public ResponseEntity<?> getDetail(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @PathVariable("id") Long id
    ) {
        try {
            TreasuryHeaderDTO result = treasuryHeaderService.getDetail(cid, uid, id);
            return ResponseUtils.handlerSuccess(result);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/search")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Search all Transaction with type"
            , description = "Search all Transaction "
            , tags = {"ArTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity<?> search(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid

            , @RequestParam(value = "search", defaultValue = "#") String search
            , @RequestParam(value = "transactionTypeIds", defaultValue = "0") String transactionTypeIds
            , @RequestParam(value = "currencyIds", defaultValue = "0") String currencyIds
            , @RequestParam(value = "statusWork", defaultValue = "-1") Integer statusWork
            , Pageable pageable) {
        try {
            Page<Map<String, Object>> results = treasuryHeaderService.search(
                    cid, uid, processSearchString(search.trim()), transactionTypeIds, currencyIds, statusWork, pageable);
            return ResponseUtils.handlerSuccess(results);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PutMapping("/send-request/{id}/{state}")
    @ActionMapping(action = Permission.VIEW)
    public ResponseEntity<?> sendRequest(@RequestHeader(name = "cid") Long cid,
                                         @RequestHeader(name = "uid") String uid,
                                         @RequestHeader(value = "Accept-Language",defaultValue = "") String locale,
                                         @PathVariable("id") Long id,
                                         @PathVariable("state") Integer state,
                                         @RequestParam(value = "include",defaultValue = "") Set<String> include,
                                         @RequestBody TreasuryHeaderDTO req) {
        try {
            req.setLocale(locale);
            return ResponseUtils.handlerSuccess(this.treasuryHeaderService.sendRequest(cid, id, uid, state, req, include));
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
            treasuryHeaderService.finishRequest(cid,uid,data,state);
            return ResponseUtils.handlerSuccess();
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

//    @GetMapping("/byProcessInstance/{id}")
//    @ActionMapping(action = Permission.VIEW)
//    protected ResponseEntity<?> get(@RequestHeader(name = "cid") Long cid
//            , @RequestHeader(name = "uid") String uid
//            , @PathVariable(value = "id") Long id) {
//        try {
//            Long formId = treasuryHeaderService.getByProcessInstance(cid, uid, id);
//            return ResponseUtils.handlerSuccess(formId);
//        } catch (Exception ex) {
//            return ResponseUtils.handlerException(ex);
//        }
//    }

    @GetMapping("/count-task")
    protected ResponseEntity<?> countTask(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid
    ) {
        try {
            return ResponseUtils.handlerSuccess(treasuryHeaderService.countTask(RequestContext.of(cid, uid)));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }
}
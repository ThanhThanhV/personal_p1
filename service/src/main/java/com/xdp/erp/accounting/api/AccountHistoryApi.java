











































package com.xdp.erp.accounting.api;

import com.xdp.erp.accounting.request.RebuildAccountHistoryRequest;
import com.xdp.erp.accounting.service.AccountHistoryService;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.policy.utils.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("account-history")
@RequiredArgsConstructor
@Tag(name = "AccountHistory", description = "AccountHistory API ")
public class AccountHistoryApi {
    private final AccountHistoryService service;

    private final ErpMdModuleService erpMdModuleService;

    @GetMapping("{id}")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View AccountHistory by Id "
            , description = "View single AccountHistory, path param is AccountHistoryId"
            , tags = { "AccountHistory" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getById(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @Parameter(description = "Path Variable") @PathVariable(value = "id") Long id){
        try {
            return ResponseUtils.handlerSuccess(service.findByCompanyIdAndId(cid, id).toDTO());
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

//    @GetMapping("/account")
//    @ActionMapping(action = Permission.VIEW)
//    @Operation(summary = "View AccountHistory by Id "
//            , description = "View single AccountHistory, path param is AccountHistoryId"
//            , tags = { "AccountHistory" }
//    )
//    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
//            , schema = @Schema(implementation = String.class))
//    protected ResponseEntity getByAccountId(
//            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
//            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
//            , @RequestParam(value = "accountIds") String accountIds
//            , @RequestParam(value = "periodId") Long periodId){
//        try {
//            return ResponseUtils.handlerSuccess(service.listAccountHistory(cid, uid, periodId, accountIds));
//        } catch (Exception ex) {
//            return ResponseUtils.handlerException(ex);
//        }
//    }

    @GetMapping("/get-end-balance")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View AccountHistory by Id "
            , description = "View single AccountHistory, path param is AccountHistoryId"
            , tags = { "AccountHistory" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getByAccountId(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestParam(value = "accountIds") String accountIds
            , @RequestParam(value = "carryForwardId") Long carryForwardId
    ){
        try {
            return ResponseUtils.handlerSuccess(service.getEndBalance(cid, accountIds, carryForwardId));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/re-update-account-history")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Re Update Account History"
            , description = "Re Update Account History"
            , tags = { "AccountHistory" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity reUpdateAccountHistory(
            @RequestParam(value = "accountIds", required = false, defaultValue = "0") String accountIds
            , @RequestParam(value = "periodIds", required = false, defaultValue = "0") String periodIds
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.reUpdateAccountHistory(periodIds, accountIds));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/rebuild-account-history")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Rebuild/reconcile AccountHistory"
            , description = "Quét toàn bộ kỳ của các accountIds (0 = tất cả) trong công ty cid, đối chiếu với " +
            "GlTransHeader/GlTransDetails hiện tại rồi thêm bản ghi thiếu, sửa bản ghi sai, xoá (soft-delete) " +
            "bản ghi thừa còn sót lại do periodId cũ bị sai, sau đó tính lại chuỗi số dư luỹ kế. " +
            "dryRun=true (mặc định) chỉ trả về preview, không ghi DB."
            , tags = { "AccountHistory" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity rebuildAccountHistory(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody(required = false) RebuildAccountHistoryRequest request
    ) {
        try {
            RebuildAccountHistoryRequest req = request != null ? request : RebuildAccountHistoryRequest.builder().build();
            Boolean dryRun = req.getDryRun() == null || req.getDryRun();
            return ResponseUtils.handlerSuccess(service.rebuildAccountHistory(cid, uid, req.getAccountIds(), dryRun));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

}













































package com.xdp.erp.accounting.api;

import com.xdp.erp.accounting.dto.UpdateAccountHistoryDTO;
import com.xdp.erp.accounting.service.AccountHistoryService;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.erp.md.share.dto.AccountHistoryDTO;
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

import java.util.List;

@RestController
@RequestMapping("account-history")
@RequiredArgsConstructor
@Tag(name = "AccountHistory", description = "AccountHistory API ")
public class AccountHistoryApi {
    private final AccountHistoryService service;

    private final ErpMdModuleService erpMdModuleService;
    
//    @PostMapping()
//    @ActionMapping(action = Permission.CREATE)
//    @Operation(summary = "Create single AccountHistory"
//            , description = "Create single AccountHistory"
//            , tags = { "AccountHistory" }
//    )
//    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
//            , schema = @Schema(implementation = String.class))
//    protected ResponseEntity create(
//            @Parameter(description = "Id of Company") @RequestHeader Long cid
//            , @Parameter(description = "Id of User") @RequestHeader String uid
//            , @RequestBody AccountHistoryDTO dto) {
//        try {
//            return ResponseUtils.handlerSuccess(service.create(cid, uid, dto));
//        } catch (Exception ex) {
//            return ResponseUtils.handlerException(ex);
//        }
//    }

    @GetMapping("{id}")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View AccountHistory by Id "
            , description = "View single AccountHistory, path param is AccountHistoryId"
            , tags = { "AccountHistory" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getById(
            @Parameter(description = "Id of Company") @RequestHeader Long cid
            , @Parameter(description = "Id of User") @RequestHeader String uid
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
//            @Parameter(description = "Id of Company") @RequestHeader Long cid
//            , @Parameter(description = "Id of User") @RequestHeader String uid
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
            @Parameter(description = "Id of Company") @RequestHeader Long cid
            , @Parameter(description = "Id of User") @RequestHeader String uid
            , @RequestParam(value = "accountIds") String accountIds
            , @RequestParam(value = "carryForwardId") Long carryForwardId
    ){
        try {
            return ResponseUtils.handlerSuccess(service.getEndBalance(cid, accountIds, carryForwardId));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/save-end-balance")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "save end balance of account history after forward"
            , description = "save end balance of account history after forward"
            , tags = { "AccountHistory" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getByAccountId(
            @Parameter(description = "Id of Company") @RequestHeader Long cid
            , @Parameter(description = "Id of User") @RequestHeader String uid
            , @RequestParam(value = "carryForwardId") Long carryForwardId
            , @RequestBody List<UpdateAccountHistoryDTO> dtos){
        try {
            return ResponseUtils.handlerSuccess(service.saveAmount(cid, uid, carryForwardId, dtos));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

}

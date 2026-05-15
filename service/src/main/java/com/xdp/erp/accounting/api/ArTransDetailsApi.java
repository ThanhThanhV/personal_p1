package com.xdp.erp.accounting.api;

import com.xdp.erp.accounting.service.ArTransDetailsService;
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
@RequestMapping("ar-trans-details")
@RequiredArgsConstructor
@Tag(name = "Ar Trans Details", description = "Ar Trans Details ")
public class ArTransDetailsApi {
    private final ArTransDetailsService service;



    @GetMapping("/list-by-header/{headerId}")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View Ar Trans Details by headerId "
            , description = "View Ar Trans Details by headerId, path param is TransactionId"
            , tags = { "ArTransDetails" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getById(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @Parameter(description = "Path Variable") @PathVariable(value = "headerId") Long headerId){
        try {
            return ResponseUtils.handlerSuccess(service.listByArTransHeaderId(cid, headerId));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/get-all")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View Ar Trans Details by headerId "
            , description = "View Ar Trans Details by headerId, path param is TransactionId"
            , tags = { "ArTransDetails" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getAll(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestParam(value = "status", defaultValue = "-1") Integer status){
        try {
            return ResponseUtils.handlerSuccess(service.getAll(cid, status));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/list-by-contra-status")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View Ar Trans Details by contra status "
            , description = "View Ar Trans Details by contra status, path param is contra status"
            , tags = { "ArTransDetails" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity listByClearingStatus(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestParam(value = "clearingStatus", defaultValue = "-1") Integer clearingStatus){
        try {
            return ResponseUtils.handlerSuccess(service.listByClearingStatus(cid, clearingStatus));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/count-by-accountId")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Count Ar Trans Details by accountId "
            , description = "Count Ar Trans Details by accountId, path param is accountId"
            , tags = { "ArTransDetails" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity countByAccountId(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestParam(value = "accountId") Long accountId){
        try {
            return ResponseUtils.handlerSuccess(service.countByAccountId(cid, accountId));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

}

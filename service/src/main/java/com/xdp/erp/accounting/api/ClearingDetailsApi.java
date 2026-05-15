package com.xdp.erp.accounting.api;

import com.xdp.erp.accounting.service.ClearingDetailsService;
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
@RequestMapping("clearing-details")
@RequiredArgsConstructor
@Tag(name = "Clearing Details", description = "Clearing Details ")
public class ClearingDetailsApi {
    
    private final ClearingDetailsService service;



    @GetMapping("/list-by-header/{headerId}")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View Clearing Details by headerId "
            , description = "View Clearing Details by headerId, path param is TransactionId"
            , tags = { "ClearingDetails" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getById(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @Parameter(description = "Path Variable") @PathVariable(value = "headerId") Long headerId){
        try {
            return ResponseUtils.handlerSuccess(service.listByClearingHeaderId(cid, headerId));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/get-all")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View Clearing Details by headerId "
            , description = "View Clearing Details by headerId, path param is TransactionId"
            , tags = { "ClearingDetails" }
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

}

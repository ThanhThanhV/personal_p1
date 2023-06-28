package com.xdp.erp.accounting.api;

import com.xdp.erp.accounting.service.ExRateEvaluateService;
import com.xdp.erp.md.share.request.ApproveRequest;
import com.xdp.erp.md.share.request.CreateExRateEvaluate;
import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.policy.utils.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;


import java.util.Date;
import java.util.List;

import static com.xdp.erp.md.share.utils.SqlUtil.processSearchString;

@RestController
@RequestMapping("ex-rate-evaluate")
@RequiredArgsConstructor
@Tag(name = "Exchange Rate Evaluate", description = "Exchange Rate Evaluate API ")
public class ExchangeRateEvaluateApi {
    private final ExRateEvaluateService service;

    @PostMapping("")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Create TransactionHeader with mutil Items"
            , description = "Create single Transaction"
            , tags = { "TransactionHeader" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity create(
            @Parameter(description = "Id of Company") @RequestHeader Long cid
            , @Parameter(description = "Id of User") @RequestHeader String uid
            , @RequestBody CreateExRateEvaluate request) {
        try {
            return ResponseUtils.handlerSuccess(service.create(cid, uid, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PutMapping("/{id}")
    @ActionMapping(action = Permission.UPDATE)
    @Operation(summary = "Update ExRateEvaluate by Id "
            , description = "Update single ExRateEvaluate, path param is TransactionId"
            , tags = { "ExRateEvaluate" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity update(
            @Parameter(description = "Id of Company") @RequestHeader Long cid
            , @Parameter(description = "Id of User") @RequestHeader String uid
            , @Parameter(description = "Path Variable") @PathVariable(value = "id") Long id
            , @RequestBody CreateExRateEvaluate dto) {
        try {
            return ResponseUtils.handlerSuccess(service.update(cid, uid, id, dto));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("{id}")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View Transaction by Id "
            , description = "View single Transaction, path param is TransactionId"
            , tags = { "TransactionHeader" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getById(
            @Parameter(description = "Id of Company") @RequestHeader Long cid
            , @Parameter(description = "Id of User") @RequestHeader String uid
            , @Parameter(description = "Path Variable") @PathVariable(value = "id") Long id){
        try {
            return ResponseUtils.handlerSuccess(service.findByCompanyIdAndId(cid, id));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/items/{id}")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View EREItems by Id "
            , description = "View EREItems, path param is ExchangeRateEvaluateId"
            , tags = { "ExchangeRateEvaluate" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getItemsById(
            @Parameter(description = "Id of Company") @RequestHeader Long cid
            , @Parameter(description = "Id of User") @RequestHeader String uid
            , @Parameter(description = "Path Variable") @PathVariable(value = "id") Long id){
        try {
            return ResponseUtils.handlerSuccess(service.listByExchangeRateEvaluateId(cid, id));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }
    @DeleteMapping("{id}")
    @ActionMapping(action = Permission.DELETE)
    @Operation(summary = "Delete Transaction by Id "
            , description = "Delete single Transaction, path param is TransactionId"
            , tags = { "TransactionHeader" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity deleteById(
            @Parameter(description = "Id of Company") @RequestHeader Long cid
            , @Parameter(description = "Id of User") @RequestHeader String uid
            , @Parameter(description = "Path Variable") @PathVariable(value = "id") Long id){
        try {
            return ResponseUtils.handlerSuccess(service.markDelete(cid, uid, id));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/search")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View Transactions by referenceId and transType "
            , description = "View Transactions by referenceId and transType"
            , tags = { "TransactionHeader" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getByReferenceId(
            @Parameter(description = "Id of Company") @RequestHeader Long cid
            , @Parameter(description = "Id of User") @RequestHeader String uid
            , @RequestParam(value = "search", defaultValue = "#") String search
            , @RequestParam(value = "exRateEvaluateStage", required = false) String exRateEvaluateStage
            , @RequestParam(value = "fromDate", required = false) Date fromDate
            , @RequestParam(value = "toDate", required = false) Date toDate
            , Pageable pageable){
        try {
            return ResponseUtils.handlerSuccess(service.search(cid, processSearchString(search), exRateEvaluateStage,
                    fromDate, toDate, pageable));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/change-stage")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Change Stage ExchangeRateEvaluate"
            , description = "Change Stage ExchangeRateEvaluate"
            , tags = { "ExchangeRateEvaluate" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity approve(
            @Parameter(description = "Id of Company") @RequestHeader Long cid
            , @Parameter(description = "Id of User") @RequestHeader String uid
            , @RequestBody ApproveRequest request) {
        try {
            return ResponseUtils.handlerSuccess(service.changeStage(cid, uid, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/mass-change-stage")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Change Stage ExchangeRateEvaluate "
            , description = "Change Stage ExchangeRateEvaluate"
            , tags = { "ExchangeRateEvaluate" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity massChangeStage(
            @Parameter(description = "Id of Company") @RequestHeader Long cid
            , @Parameter(description = "Id of User") @RequestHeader String uid
            , @RequestBody List<ApproveRequest> request) {
        try {
            return ResponseUtils.handlerSuccess(service.massChangeStage(cid, uid, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/posting/{id}")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View EREPosting by Id "
            , description = "View EREPosting, path param is ExchangeRateEvaluateId"
            , tags = { "ExchangeRateEvaluate" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getPostingById(
            @Parameter(description = "Id of Company") @RequestHeader Long cid
            , @Parameter(description = "Id of User") @RequestHeader String uid
            , @Parameter(description = "Path Variable") @PathVariable(value = "id") Long id){
        try {
            return ResponseUtils.handlerSuccess(service.listEREPostingById(cid, id));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }
}

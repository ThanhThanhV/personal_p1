package com.xdp.erp.accounting.api;

import com.xdp.erp.accounting.service.ERERateService;
import com.xdp.erp.accounting.service.ExRateEvaluateService;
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



import static com.xdp.erp.md.share.utils.SqlUtil.processSearchString;

@RestController
@RequestMapping("ex-rate-evaluate")
@RequiredArgsConstructor
@Tag(name = "Exchange Rate Evaluate", description = "Exchange Rate Evaluate API ")
public class ExchangeRateEvaluateApi {
    private final ExRateEvaluateService service;
//    @GetMapping("/search")
//    @ActionMapping(action = Permission.VIEW)
//    @Operation(summary = "Search all Transaction with type"
//            , description = "Search all Transaction "
//            , tags = { "Transaction"  }
//    )
//    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
//            , schema = @Schema(implementation = String.class))
//    protected ResponseEntity search(
//            @Parameter(description = "Id of Company") @RequestHeader Long cid
//            , @Parameter(description = "Id of User") @RequestHeader String uid
//
//            , @RequestParam(value = "search", defaultValue = "#") String search
//            , @RequestParam(value = "transactionTypeIds", defaultValue = "0") String transactionTypeIds
//            , @RequestParam(value = "exchangeRateIds", defaultValue = "0") String exchangeRateIds
//            , @RequestParam(value = "transactionStages", defaultValue = "0") String transactionStages
//            , @RequestParam(value = "fromDate", required = false) Date fromDate
//            , @RequestParam(value = "toDate", required = false) Date toDate
//            , Pageable pageable) {
//        try{
//            Page<Map<String, Object>> results = service.search(cid, uid, search, transactionTypeIds, exchangeRateIds, transactionStages, fromDate, toDate, pageable);
//            return ResponseUtils.handlerSuccess(results);
//        } catch (Exception ex) {
//            return ResponseUtils.handlerException(ex);
//        }
//    }

//    @GetMapping("/search-by-type")
//    @ActionMapping(action = Permission.VIEW)
//    @Operation(summary = "Search all Transaction with type"
//            , description = "Search all Transaction "
//            , tags = { "Transaction"  }
//    )
//    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
//            , schema = @Schema(implementation = String.class))
//    protected ResponseEntity searchByType(
//            @Parameter(description = "Id of Company") @RequestHeader Long cid
//            , @Parameter(description = "Id of User") @RequestHeader String uid
//
//            , @RequestParam(value = "search", defaultValue = "#") String search
//            , @RequestParam(value = "transactionTypeIds", defaultValue = "0") String transactionTypeIds
//            , @RequestParam(value = "exchangeRateIds", defaultValue = "0") String exchangeRateIds
//            , @RequestParam(value = "transactionStages", defaultValue = "0") String transactionStages
//            , @RequestParam(value = "fromDate", required = false) Date fromDate
//            , @RequestParam(value = "toDate", required = false) Date toDate
//            , @RequestParam(value = "transType", defaultValue = "0") Integer transType
//            , Pageable pageable) {
//        try{
//            Page<Map<String, Object>> results = service.searchByType(cid, uid, search, transactionTypeIds, exchangeRateIds, transactionStages, fromDate, toDate, transType, pageable);
//            return ResponseUtils.handlerSuccess(results);
//        } catch (Exception ex) {
//            return ResponseUtils.handlerException(ex);
//        }
//    }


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

//    @PostMapping("create-single-header")
//    @ActionMapping(action = Permission.CREATE)
//    @Operation(summary = "Create TransactionHeader "
//            , description = "Create single Transaction"
//            , tags = { "TransactionHeader" }
//    )
//    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
//            , schema = @Schema(implementation = String.class))
//    protected ResponseEntity create(
//            @Parameter(description = "Id of Company") @RequestHeader Long cid
//            , @Parameter(description = "Id of User") @RequestHeader String uid
//            , @RequestBody TransactionHeaderDTO request) {
//        try {
//            return ResponseUtils.handlerSuccess(service.createSingleTransactionHeader(cid, uid, request));
//        } catch (Exception ex) {
//            return ResponseUtils.handlerException(ex);
//        }
//    }
//
//    @PostMapping("/create-multi")
//    @ActionMapping(action = Permission.CREATE)
//    @Operation(summary = "Create multi TransactionHeader"
//            , description = "Create multi TransactionHeader"
//            , tags = { "TransactionHeader" }
//    )
//    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
//            , schema = @Schema(implementation = String.class))
//    protected ResponseEntity createMulti(
//            @Parameter(description = "Id of Company") @RequestHeader Long cid
//            , @Parameter(description = "Id of User") @RequestHeader String uid
//            , @RequestBody List<CreateTransactionHeader> dto) {
//        try {
//            return ResponseUtils.handlerSuccess(service.createMulti(cid, uid, dto));
//        } catch (Exception ex) {
//            return ResponseUtils.handlerException(ex);
//        }
//    }
//
//    @PostMapping("/edit")
//    @ActionMapping(action = Permission.CREATE)
//    @Operation(summary = "Edit TransactionHeader "
//            , description = "Create another Transaction from old transaction"
//            , tags = { "TransactionHeader" }
//    )
//    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
//            , schema = @Schema(implementation = String.class))
//    protected ResponseEntity editFrom(
//            @Parameter(description = "Id of Company") @RequestHeader Long cid
//            , @Parameter(description = "Id of User") @RequestHeader String uid
//            , @RequestBody CreateTransactionHeader request) {
//        try {
//            return ResponseUtils.handlerSuccess(service.editFrom(cid, uid, request));
//        } catch (Exception ex) {
//            return ResponseUtils.handlerException(ex);
//        }
//    }
//
//    @PostMapping("/change-stage")
//    @ActionMapping(action = Permission.CREATE)
//    @Operation(summary = "Change Stage TransactionHeader "
//            , description = "Change Stage TransactionHeader"
//            , tags = { "TransactionHeader" }
//    )
//    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
//            , schema = @Schema(implementation = String.class))
//    protected ResponseEntity approve(
//            @Parameter(description = "Id of Company") @RequestHeader Long cid
//            , @Parameter(description = "Id of User") @RequestHeader String uid
//            , @RequestBody ApproveTransactionRequest request) {
//        try {
//            return ResponseUtils.handlerSuccess(service.changeStage(cid, uid, request));
//        } catch (Exception ex) {
//            return ResponseUtils.handlerException(ex);
//        }
//    }
//
//    @PostMapping("/mass-change-stage")
//    @ActionMapping(action = Permission.CREATE)
//    @Operation(summary = "Change Stage TransactionHeader "
//            , description = "Change Stage TransactionHeader"
//            , tags = { "TransactionHeader" }
//    )
//    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
//            , schema = @Schema(implementation = String.class))
//    protected ResponseEntity massChangeStage(
//            @Parameter(description = "Id of Company") @RequestHeader Long cid
//            , @Parameter(description = "Id of User") @RequestHeader String uid
//            , @RequestBody List<ApproveTransactionRequest> request) {
//        try {
//            return ResponseUtils.handlerSuccess(service.massChangeStage(cid, uid, request));
//        } catch (Exception ex) {
//            return ResponseUtils.handlerException(ex);
//        }
//    }
//
//
////    @PostMapping("/create-multi-adjust")
////    @ActionMapping(action = Permission.CREATE_ADJUST)
////    @Operation(summary = "Create Transaction with mutil Items"
////            , description = "Create single Transaction"
////            , tags = { "Transaction" }
////    )
////    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
////            , schema = @Schema(implementation = String.class))
////    protected ResponseEntity createMultiAdjust(
////            @Parameter(description = "Id of Company") @RequestHeader Long cid
////            , @Parameter(description = "Id of User") @RequestHeader String uid
////            , @RequestBody CreateTransactionAdjustRequest request) {
////        try {
////            return ResponseUtils.handlerSuccess(service.createMultiAdjust(cid, uid, request));
////        } catch (Exception ex) {
////            return ResponseUtils.handlerException(ex);
////        }
////    }
//
//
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
//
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
    @Operation(summary = "View Transaction by Id "
            , description = "View single Transaction, path param is TransactionId"
            , tags = { "TransactionHeader" }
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
//
//    @DeleteMapping("/delete-multi")
//    @ActionMapping(action = Permission.DELETE)
//    @Operation(summary = "Delete Transaction by Id "
//            , description = "Delete single Transaction, path param is TransactionId"
//            , tags = { "TransactionHeader" }
//    )
//    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
//            , schema = @Schema(implementation = String.class))
//    protected ResponseEntity deleteById(
//            @Parameter(description = "Id of Company") @RequestHeader Long cid
//            , @Parameter(description = "Id of User") @RequestHeader String uid
//            , @RequestBody DeleteDTO dto){
//        try {
//            return ResponseUtils.handlerSuccess(service.deleteMulti(cid, uid, dto));
//        } catch (Exception ex) {
//            return ResponseUtils.handlerException(ex);
//        }
//    }
//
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
            , Pageable pageable){
        try {
            return ResponseUtils.handlerSuccess(service.search(cid, processSearchString(search), pageable));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }
}

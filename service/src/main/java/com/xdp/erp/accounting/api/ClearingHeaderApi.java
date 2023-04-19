package com.xdp.erp.accounting.api;

import com.xdp.erp.accounting.request.CreateClearingHeaderDTO;
import com.xdp.erp.accounting.service.ClearingHeaderService;
import com.xdp.erp.md.share.dto.DeleteDTO;
import com.xdp.erp.md.share.request.ApproveRequest;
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

import java.util.Date;
import java.util.List;
import java.util.Map;

import static com.xdp.erp.md.share.utils.SqlUtil.processSearchString;

@RestController
@RequestMapping("clearing-header")
@RequiredArgsConstructor
@Tag(name = "Clearing Header", description = "Ar Trans Header ")
public class ClearingHeaderApi {
    private final ClearingHeaderService service;

//    @GetMapping("/search")
//    @ActionMapping(action = Permission.VIEW)
//    @Operation(summary = "Search Clearing
//            , description = "Search all Clearing Header "
//            , tags = { "Clearing Header"  }
//    )
//    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
//            , schema = @Schema(implementation = String.class))
//    protected ResponseEntity search(
//            @Parameter(description = "Id of Company") @RequestHeader Long cid
//            , @Parameter(description = "Id of User") @RequestHeader String uid
//
//            , @RequestParam(value = "search", defaultValue = "#") String search
//            , @RequestParam(value = "Clearing HeaderTypeIds", defaultValue = "0") String Clearing HeaderTypeIds
//            , @RequestParam(value = "exchangeRateIds", defaultValue = "0") String exchangeRateIds
//            , @RequestParam(value = "Clearing HeaderStages", defaultValue = "0") String Clearing HeaderStages
//            , @RequestParam(value = "fromDate", required = false) Date fromDate
//            , @RequestParam(value = "toDate", required = false) Date toDate
//            , Pageable pageable) {
//        try{
//            Page<Map<String, Object>> results = service.search(cid, uid, processSearchString(search), Clearing HeaderTypeIds, exchangeRateIds, Clearing HeaderStages, fromDate, toDate, pageable);
//            return ResponseUtils.handlerSuccess(results);
//        } catch (Exception ex) {
//            return ResponseUtils.handlerException(ex);
//        }
//    }

//    @GetMapping("/list")
//    @ActionMapping(action = Permission.VIEW)
//    @Operation(summary = "Search all Clearing Header with type"
//            , description = "Search all Clearing Header "
//            , tags = { "Clearing Header"  }
//    )
//    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
//            , schema = @Schema(implementation = String.class))
//    protected ResponseEntity list(
//            @Parameter(description = "Id of Company") @RequestHeader Long cid
//            , @Parameter(description = "Id of User") @RequestHeader String uid
//            , @Parameter(description = "CustomerId") @RequestParam(value = "customerId", defaultValue = "0") Long customerId) {
//        try{
//            List<Map<String, Object>> results = service.list(cid, uid, customerId);
//            return ResponseUtils.handlerSuccess(results);
//        } catch (Exception ex) {
//            return ResponseUtils.handlerException(ex);
//        }
//    }


    @PostMapping("")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Create ClearingHeader with mutil Items"
            , description = "Create single Clearing Header"
            , tags = { "ClearingHeader" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity create(
            @Parameter(description = "Id of Company") @RequestHeader Long cid
            , @Parameter(description = "Id of User") @RequestHeader String uid
            , @RequestBody CreateClearingHeaderDTO request) {
        try {
            return ResponseUtils.handlerSuccess(service.create(cid, uid, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }
    

    @PostMapping("/create-multi")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Create multi ClearingHeader"
            , description = "Create multi ClearingHeader"
            , tags = { "ClearingHeader" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity createMulti(
            @Parameter(description = "Id of Company") @RequestHeader Long cid
            , @Parameter(description = "Id of User") @RequestHeader String uid
            , @RequestBody List<CreateClearingHeaderDTO> dto) {
        try {
            return ResponseUtils.handlerSuccess(service.createMulti(cid, uid, dto));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/change-stage")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Change Stage ClearingHeader "
            , description = "Change Stage ClearingHeader"
            , tags = { "ClearingHeader" }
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
    @Operation(summary = "Change Stage ClearingHeader "
            , description = "Change Stage ClearingHeader"
            , tags = { "ClearingHeader" }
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

    @GetMapping("{id}")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View Clearing Header by Id "
            , description = "View single Clearing Header, path param is Clearing HeaderId"
            , tags = { "ClearingHeader" }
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

    @DeleteMapping("{id}")
    @ActionMapping(action = Permission.DELETE)
    @Operation(summary = "Delete Clearing Header by Id "
            , description = "Delete Clearing Header, path param is Clearing HeaderId"
            , tags = { "ClearingHeader" }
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

    @DeleteMapping("/delete-multi")
    @ActionMapping(action = Permission.DELETE)
    @Operation(summary = "Delete Clearing Header by Id "
            , description = "Delete single Clearing Header, path param is Clearing HeaderId"
            , tags = { "ClearingHeader" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity deleteById(
            @Parameter(description = "Id of Company") @RequestHeader Long cid
            , @Parameter(description = "Id of User") @RequestHeader String uid
            , @RequestBody DeleteDTO dto){
        try {
            return ResponseUtils.handlerSuccess(service.deleteMulti(cid, uid, dto));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }
}

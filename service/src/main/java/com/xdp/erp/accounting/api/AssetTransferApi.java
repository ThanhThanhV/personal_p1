package com.xdp.erp.accounting.api;

import com.xdp.erp.accounting.dto.AssetTransferDTO;
import com.xdp.erp.accounting.request.CreateFaTransHeader;
import com.xdp.erp.accounting.request.oldMd.ApproveTransactionRequest;
import com.xdp.erp.accounting.request.oldMd.ApproveRequest;
import com.xdp.erp.accounting.service.AssetTransferService;
import com.xdp.erp.accounting.utils.DateTimeUtils;
import com.xdp.lib.annotation.ActionMapping;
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

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static com.xdp.erp.accounting.utils.DateTimeUtils.normalizeFromDate;
import static com.xdp.erp.accounting.utils.DateTimeUtils.normalizeToDateExclusive;
import static com.xdp.erp.accounting.utils.SqlUtil.processSearchString;
@RestController
@RequestMapping("asset-transfer")
@RequiredArgsConstructor
@Tag(name = "Asset Transfer", description = "Asset Transfer")
public class AssetTransferApi {

    private final AssetTransferService service;

    @GetMapping("/search")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Search all AssetTransfer with type"
            , description = "Search all AssetTransfer "
            , tags = { "AssetTransfer" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity search(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid

            , @RequestParam(value = "search", defaultValue = "#") String search
            , @RequestParam(value = "assetIds", defaultValue = "0") String assetIds
            , @RequestParam(value = "assetGroupIds", defaultValue = "0") String assetGroupIds
            , @RequestParam(value = "fromTransferDate", required = false) String fromTransferDate
            , @RequestParam(value = "toTransferDate", required = false) String toTransferDate
            , Pageable pageable) {
        try{
            Instant fromDateInstant = DateTimeUtils.convertStringToInstant(fromTransferDate);
            Instant toDateInstant = DateTimeUtils.convertStringToInstant(toTransferDate);
            Page<Map<String, Object>> results = service.search(cid, uid, processSearchString(search), assetIds, assetGroupIds,  normalizeFromDate(fromDateInstant), normalizeToDateExclusive(toDateInstant), pageable);
            return ResponseUtils.handlerSuccess(results);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/list")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "List all AssetTransfer with type"
            , description = "List all AssetTransfer "
            , tags = { "AssetTransfer"  }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity list(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid ){
        try{
            List<Map<String, Object>> results = service.list(cid, uid);
            return ResponseUtils.handlerSuccess(results);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Create AssetTransfer"
            , description = "Create AssetTransfer"
            , tags = { "AssetTransfer" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity create(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody AssetTransferDTO request) {
        try {
            return ResponseUtils.handlerSuccess(service.create(cid, uid, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PutMapping("/{id}")
    @ActionMapping(action = Permission.UPDATE)
    @Operation(summary = "Update AssetTransfer by Id "
            , description = "Update single AssetTransfer, path param is AssetTransferId"
            , tags = { "AssetTransfer" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity update(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @Parameter(description = "Path Variable") @PathVariable(value = "id") Long id
            , @RequestBody AssetTransferDTO dto) {
        try {
            return ResponseUtils.handlerSuccess(service.update(cid, uid, id, dto));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("{id}")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View AssetTransfer by Id "
            , description = "View single AssetTransfer, path param is AssetTransferId"
            , tags = { "AssetTransfer" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getById(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @Parameter(description = "Path Variable") @PathVariable(value = "id") Long id){
        try {
            return ResponseUtils.handlerSuccess(service.findByCompanyIdAndId(cid, uid, id));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @DeleteMapping("{id}")
    @ActionMapping(action = Permission.DELETE)
    @Operation(summary = "Delete AssetTransfer by Id "
            , description = "Delete single AssetTransfer, path param is AssetTransferId"
            , tags = { "AssetTransfer" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity deleteById(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @Parameter(description = "Path Variable") @PathVariable(value = "id") Long id){
        try {
            return ResponseUtils.handlerSuccess(service.markDelete(cid, uid, id));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/change-stage")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Change Stage TransactionHeader "
            , description = "Change Stage TransactionHeader"
            , tags = {"GlTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity approve(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody ApproveTransactionRequest request) {
        try {
            return ResponseUtils.handlerSuccess(service.changeStage(cid, uid, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/create-hcm")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Create AssetTransfer"
            , description = "Create AssetTransfer"
            , tags = { "AssetTransfer" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity createHcm(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody AssetTransferDTO request) {
        try {
            return ResponseUtils.handlerSuccess(service.createHcm(cid, uid, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }
}

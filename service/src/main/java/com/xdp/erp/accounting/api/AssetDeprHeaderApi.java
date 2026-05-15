package com.xdp.erp.accounting.api;

import com.xdp.erp.accounting.dto.AssetDeprHeaderDTO;
import com.xdp.erp.accounting.request.CreateFaTransHeader;
import com.xdp.erp.accounting.service.AssetDeprHeaderService;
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

import java.util.List;

import static com.xdp.erp.accounting.utils.SqlUtil.processSearchString;

@RestController
@RequestMapping("asset-depr-header")
@RequiredArgsConstructor
@Tag(name = "AssetDeprHeader", description = "AssetDeprHeader API ")
public class AssetDeprHeaderApi {
    private final AssetDeprHeaderService service;

    @GetMapping("/search")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Search all Asset depr header with type"
            , description = "Search all Asset depr header "
            , tags = { "AssetDeprHeader"  }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity search(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid

            , @RequestParam(value = "search", defaultValue = "#") String search
            , @RequestParam(value = "fiscalYearId", defaultValue = "0") Long fiscalYearId
            , @RequestParam(value = "periodId", defaultValue = "0") Long periodId
            , @RequestParam(value = "deprType", defaultValue = "0") Integer deprType
            , Pageable pageable) {
        try{
            return ResponseUtils.handlerSuccess(service.search(cid, uid, processSearchString(search), fiscalYearId, periodId, deprType, pageable));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }
    @PostMapping("")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Create Asset depr header"
            , description = "Create Asset depr header"
            , tags = {"Asset depr header"})
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    public ResponseEntity create(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody AssetDeprHeaderDTO payload) {
        try {
            return ResponseUtils.handlerSuccess(service.create(cid, uid, payload, false));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PutMapping("{id}")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Create Asset depr header"
            , description = "Create Asset depr header"
            , tags = {"Asset depr header"})
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    public ResponseEntity update(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @Parameter(description = "Path Variable") @PathVariable(value = "id") Long id
            , @RequestBody AssetDeprHeaderDTO payload) {
        try {
            return ResponseUtils.handlerSuccess(service.update(cid, uid, id, payload));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("{id}")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View Asset depr header by Id "
            , description = "View single Asset depr header, path param is id"
            , tags = { "Asset depr header" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getById(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @Parameter(description = "Path Variable") @PathVariable(value = "id") Long id){
        try {
            return ResponseUtils.handlerSuccess(service.getById(cid, uid, id));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/fa-trans")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Create FaTransHeader with mutil Items"
            , description = "Create FaTransHeader with mutil Items"
            , tags = {"FaTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity createFaTrans(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody CreateFaTransHeader request) {
        try {
            return ResponseUtils.handlerSuccess(service.createFaTrans(cid, uid, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/check-cancel")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "check cancel"
            , description = "check cancel"
            , tags = {"AssetDeprHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity checkCancel(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestParam(value = "id") Long id) {
        try {
            return ResponseUtils.handlerSuccess(service.checkCancel(cid, id , uid));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/cancel")
    @ActionMapping(action = Permission.CANCEL)
    @Operation(summary = "Cancel AssetDepr by Id"
            , description = "Cancel AssetDepr by Id"
            , tags = {"AssetDeprHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity cancel(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestParam(value = "id") Long id
            , @RequestParam(value = "postingTypeId") Integer postingTypeId
            , @RequestParam(value = "invoiceFormatId", required = false) Long invoiceFormatId) {
        try {
            return ResponseUtils.handlerSuccess(service.cancel(cid, uid, id , postingTypeId , invoiceFormatId));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("get-by-document-numbers")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View AssetDeprHeaders by document numbers"
            , description = "Get AssetDeprHeaders by documentNumbers"
            , tags = {"AssetDeprHeader"}
    )

    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    public ResponseEntity getListByDocumentNumbersAndDeprType(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "deprType") @RequestHeader(required = false) Integer deprType,
            @RequestBody List<String> documentNumbers) {
        try {
            return ResponseUtils.handlerSuccess(service.getListByDocumentNumbersAndDeprType(cid, deprType, documentNumbers));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }


}

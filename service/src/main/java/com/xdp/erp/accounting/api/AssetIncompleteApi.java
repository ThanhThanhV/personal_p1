package com.xdp.erp.accounting.api;

import com.xdp.erp.accounting.dto.AssetIncompleteDTO;
import com.xdp.erp.accounting.dto.AssetIncompleteFilterDTO;
import com.xdp.erp.accounting.service.AssetIncompleteService;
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
@RequestMapping("asset-incomplete")
@RequiredArgsConstructor
@Tag(name = "AssetIncomplete", description = "AssetIncomplete API ")
public class AssetIncompleteApi {
    private final AssetIncompleteService service;

    @PostMapping("/create")
    @ActionMapping(action = Permission.CREATE)
    protected ResponseEntity create(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody AssetIncompleteDTO request) {
        try {
            return ResponseUtils.handlerSuccess(service.create(cid, uid, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PutMapping("/update")
    @ActionMapping(action = Permission.CREATE)
    protected ResponseEntity update(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody AssetIncompleteDTO request) {
        try {
            return ResponseUtils.handlerSuccess(service.update(cid, uid, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @DeleteMapping("/delete/{id}")
    @ActionMapping(action = Permission.VIEW)
    protected ResponseEntity detele(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @PathVariable(value = "id") Long id
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.delete(cid, uid, id));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/filter-asset")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "info data AssetIncomplete"
            , description = "info data AssetIncomplete"
            , tags = { "AssetIncomplete" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity filter(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @RequestBody AssetIncompleteFilterDTO request
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.getAssetByIdAndDepartmentId(cid, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }
}

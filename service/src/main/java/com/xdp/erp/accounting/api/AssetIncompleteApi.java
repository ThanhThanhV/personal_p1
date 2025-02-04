package com.xdp.erp.accounting.api;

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

    @GetMapping("/filter-asset")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "info data AssetIncomplete"
            , description = "info data AssetIncomplete"
            , tags = { "AssetIncomplete" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity filter(
            @Parameter(description = "Id of Company") @RequestHeader Long cid
            , @RequestParam(value = "assetId") Long assetId
            , @RequestParam(value = "assetName") String assetName
            , @RequestParam(value = "businessId") Long businessId
            , @RequestParam(value = "departmentId", required = false) Long departmentId
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.getAssetByIdAndDepartmentId(cid, assetId, assetName, businessId, departmentId));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }
}

package com.xdp.erp.accounting.api;

import com.xdp.erp.accounting.dto.AssetIncompleteDTO;
import com.xdp.erp.accounting.dto.AssetIncompleteFilterDTO;
import com.xdp.erp.accounting.dto.AssetSyncHcmDto;
import com.xdp.erp.accounting.service.AssetSyncHcmService;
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

import java.util.Map;

@RestController
@RequestMapping("asset-sync-hcm")
@RequiredArgsConstructor
@Tag(name = "AssetIncomplete", description = "AssetIncomplete API ")
public class AssetSyncHcmApi {
    public final AssetSyncHcmService service;

    @PostMapping("/create")
    @ActionMapping(action = Permission.CREATE)
    protected ResponseEntity create(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody AssetSyncHcmDto payload) {
        try {
            return ResponseUtils.handlerSuccess(service.create(payload, cid, uid));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PutMapping("/{id}")
    @ActionMapping(action = Permission.CREATE)
    protected ResponseEntity findOne(
            @PathVariable(value = "id") Long id,
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid) {
        try {
            return ResponseUtils.handlerSuccess(service.findOne(id, cid, uid));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/search")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "info data AssetIncomplete"
            , description = "info data AssetIncomplete"
            , tags = {"AssetIncomplete"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity search(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of Company") @RequestHeader(name = "uid") String uid
            , @RequestBody Map<String, Object> payload
            , Pageable pageable
            ) {
        try {
            return ResponseUtils.handlerSuccess(service.search(payload, cid, uid, pageable));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

}

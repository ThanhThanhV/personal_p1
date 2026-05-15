package com.xdp.erp.accounting.api;

import com.xdp.erp.accounting.service.AssetDeprHistoryService;
import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.policy.utils.Permission;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("asset-depr-history")
@RequiredArgsConstructor
@Tag(name = "asset-depr-history", description = "Ar Trans Header ")
public class AssetDeprHistoryApi {

    private final AssetDeprHistoryService assetDeprHistoryService;

    @GetMapping("/get-all")
    @ActionMapping(action = Permission.VIEW)
    protected ResponseEntity getAll(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
    ) {
        try {
            return ResponseUtils.handlerSuccess(assetDeprHistoryService.getAll(cid, uid));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }
}

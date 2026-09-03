package com.xdp.erp.accounting.api;

import com.xdp.erp.accounting.service.pos.ArInvoiceSyncService;
import com.xdp.erp.accounting.share.dto.pos.ArInvoiceSyncMessage;
import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.policy.utils.Permission;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("ar-invoice-sync")
@RequiredArgsConstructor
@Tag(name = "AR Invoice Sync", description = "Sync AR Invoice from SCM to GL")
public class ArInvoiceSyncApi {

    private final ArInvoiceSyncService arInvoiceSyncService;

    @PostMapping("/pos")
    @ActionMapping(action = Permission.CREATE)
    public ResponseEntity<?> syncPosInvoice(
            @Parameter(description = "Id of Company") @RequestHeader("cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader("uid") String uid,
            @RequestBody ArInvoiceSyncMessage message) {
        try {
            arInvoiceSyncService.syncInvoiceToAr(cid, message);
            return ResponseUtils.handlerSuccess(true);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }
}

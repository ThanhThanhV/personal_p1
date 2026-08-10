package com.xdp.erp.accounting.api;

import com.xdp.erp.accounting.request.RecalculateClearingStatusRequest;
import com.xdp.erp.accounting.service.ClearingStatusReconcileService;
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
@RequestMapping("clearing-status")
@RequiredArgsConstructor
@Tag(name = "ClearingStatus", description = "Reconcile ArTransDetails/ApTransDetails.clearingStatus")
public class ClearingStatusReconcileApi {

    private final ClearingStatusReconcileService service;

    @PostMapping("/recalculate")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Tính lại clearingStatus và blockStatus cho ArTransDetails/ApTransDetails"
            , description = "Quét toàn bộ ArTransDetails/ApTransDetails đang active của công ty cid, tính lại " +
            "2 trường dựa trên ArTransHeader/ApTransHeader hiện tại rồi ghi đè các dòng đang sai: " +
            "(1) clearingStatus = CLOSE nếu có ít nhất 1 dòng active khác tham chiếu referenceItemId (khác " +
            "chính nó) từ 1 chứng từ đang active, đã duyệt và chưa bị hủy bởi chứng từ hủy, ngược lại là " +
            "OPEN; (2) blockStatus = CLOSE nếu có ít nhất 1 dòng active khác tham chiếu tới nó từ 1 chứng từ " +
            "bình thường (không phải chứng từ hủy) đang active và chưa bị từ chối (draft/waiting/approved " +
            "đều tính), ngược lại là OPEN — duyệt 1 chứng từ hủy luôn mở lại blockStatus, không bao giờ đóng. " +
            "dryRun=true (mặc định) chỉ trả về preview danh sách thay đổi, không ghi DB."
            , tags = { "ClearingStatus" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity recalculate(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody(required = false) RecalculateClearingStatusRequest request
    ) {
        try {
            RecalculateClearingStatusRequest req = request != null ? request : RecalculateClearingStatusRequest.builder().build();
            Boolean dryRun = req.getDryRun() == null || req.getDryRun();
            return ResponseUtils.handlerSuccess(service.reconcile(cid, uid, dryRun));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }
}

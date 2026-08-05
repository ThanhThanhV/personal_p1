package com.xdp.erp.accounting.api;

import com.xdp.erp.accounting.job.service.OffsettingAccountHistoryJobService;
import com.xdp.erp.accounting.request.RebuildOffsettingAccountHistoryRequest;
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
@RequestMapping("offsetting-account-history")
@RequiredArgsConstructor
@Tag(name = "OffsettingAccountHistory", description = "OffsettingAccountHistory API")
public class OffsettingAccountHistoryApi {

    private final OffsettingAccountHistoryJobService service;
    private final OffsettingAccountHistoryJobService jobService;

    @PostMapping("/rebuild-offsetting-account-history")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Rebuild/reconcile OffsettingAccountHistory"
            , description = "Quét toàn bộ kỳ của các accountIds (0 = tất cả) trong công ty cid, đối chiếu với " +
            "OffsettingAccountItem hiện tại rồi thêm bản ghi thiếu, sửa bản ghi sai, xoá (soft-delete) bản ghi " +
            "thừa còn sót lại do periodId/fiscalYearId cũ bị sai, sau đó tính lại chuỗi số dư đầu kỳ/cuối kỳ. " +
            "dryRun=true (mặc định) chỉ trả về preview, không ghi DB."
            , tags = { "OffsettingAccountHistory" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity rebuildOffsettingAccountHistory(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody(required = false) RebuildOffsettingAccountHistoryRequest request
    ) {
        try {
            RebuildOffsettingAccountHistoryRequest req = request != null ? request : RebuildOffsettingAccountHistoryRequest.builder().build();
            Boolean dryRun = req.getDryRun() == null || req.getDryRun();
            return ResponseUtils.handlerSuccess(service.rebuildOffsettingAccountHistory(cid, uid, req.getAccountIds(), dryRun));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }
}

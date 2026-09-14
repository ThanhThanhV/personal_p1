package com.xdp.erp.accounting.new_feature.api;

import com.xdp.erp.accounting.new_feature.dto.request.RebuildAccountTreasuryHistoryRequest;
import com.xdp.erp.accounting.new_feature.service.AccountTreasuryHistoryService;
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
@RequestMapping("/account-treasury-history")
@RequiredArgsConstructor
@Tag(name = "AccountTreasuryHistoryAPI", description = "Account Treasury History API")
public class AccountTreasuryHistoryApi {

    private final AccountTreasuryHistoryService service;

    @PostMapping("/rebuild-account-treasury-history")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Rebuild/reconcile AccountTreasuryHistory"
            , description = "Quét toàn bộ kỳ của các accountIds/treasuryProfileIds (0 = tất cả) trong công ty cid, " +
            "đối chiếu với TreasuryHeader/TreasuryDetails đã duyệt hiện tại rồi thêm bản ghi thiếu, sửa bản ghi sai, " +
            "xoá (soft-delete) bản ghi thừa còn sót lại do periodId cũ bị sai, sau đó tính lại chuỗi số dư luỹ kế. " +
            "dryRun=true (mặc định) chỉ trả về preview, không ghi DB."
            , tags = {"AccountTreasuryHistory"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity<?> rebuildAccountTreasuryHistory(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody(required = false) RebuildAccountTreasuryHistoryRequest request
    ) {
        try {
            RebuildAccountTreasuryHistoryRequest req = request != null ? request : RebuildAccountTreasuryHistoryRequest.builder().build();
            Boolean dryRun = req.getDryRun() == null || req.getDryRun();
            return ResponseUtils.handlerSuccess(service.rebuild(cid, uid, req.getAccountIds(), req.getTreasuryProfileIds(), dryRun));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }
}

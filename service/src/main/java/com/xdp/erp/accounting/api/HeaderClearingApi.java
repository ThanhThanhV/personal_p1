package com.xdp.erp.accounting.api;

import com.xdp.erp.accounting.service.HeaderClearingService;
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

import java.util.Map;

/**
 * Công nợ theo hoá đơn (cấp header) - tính lại tổng công nợ / số đã thanh toán / trạng thái đóng, khoá của
 * ap_trans_header, ar_trans_header. Xem docs/thanh-toan-theo-hoa-don.md.
 */
@RestController
@RequestMapping("header-clearing")
@RequiredArgsConstructor
@Tag(name = "HeaderClearing", description = "Công nợ theo hoá đơn ở cấp header AP/AR")
public class HeaderClearingApi {

    private final HeaderClearingService service;

    @PostMapping("/recalc-all")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Tính lại công nợ cấp header cho toàn bộ chứng từ AP/AR của công ty"
            , description = "Dùng sau khi thêm cột (backfill dữ liệu cũ) và để đối soát. Tính từ dữ liệu dòng: " +
            "tổng công nợ, số đã thanh toán/cấn trừ, clearingStatus, blockStatus. Chạy theo lô, mỗi lô 1 transaction; " +
            "gọi lại nhiều lần an toàn."
            , tags = {"HeaderClearing"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity recalcAll(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
    ) {
        try {
            int[] counts = service.recalcAll(cid, uid);
            return ResponseUtils.handlerSuccess(Map.of("apHeaders", counts[0], "arHeaders", counts[1], "failed", counts[2]));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/recalc-missing")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Tính các chứng từ AP/AR đã duyệt chưa có số liệu công nợ ở header"
            , description = "Chỉ tính chứng từ có payable_base_amount null - nhanh hơn recalc-all. Chạy ngay sau khi deploy " +
            "(backfill) và khi nghi có chứng từ ghi ngoài luồng có hook. Danh sách chọn thanh toán / thu tiền / hoá đơn cần " +
            "thanh toán lọc theo cột ở header nên chứng từ chưa được tính sẽ không hiện. Gọi lại nhiều lần an toàn."
            , tags = {"HeaderClearing"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity recalcMissing(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
    ) {
        try {
            int[] counts = service.recalcMissing(cid, uid);
            return ResponseUtils.handlerSuccess(Map.of("apHeaders", counts[0], "arHeaders", counts[1], "failed", counts[2]));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/recalc")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Tính lại công nợ cấp header cho 1 chứng từ và các chứng từ nó tham chiếu tới"
            , tags = {"HeaderClearing"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity recalc(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @Parameter(description = "AP hoặc AR") @RequestParam(name = "module") HeaderClearingService.Module module
            , @Parameter(description = "Id chứng từ (ap/ar trans header)") @RequestParam(name = "headerId") Long headerId
    ) {
        try {
            service.recalc(cid, uid, service.collectAffected(cid, module, headerId));
            return ResponseUtils.handlerSuccess("success");
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }
}

package com.xdp.erp.accounting.api;

import com.xdp.erp.accounting.service.ApPaymentSignFixService;
import com.xdp.erp.accounting.service.GlSignFixService;
import com.xdp.erp.accounting.utils.DateTimeUtils;
import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.policy.utils.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

import static com.xdp.erp.accounting.utils.DateTimeUtils.normalizeFromDate;
import static com.xdp.erp.accounting.utils.DateTimeUtils.normalizeToDateExclusive;

/**
 * Data-fix: đảo dấu lại các dòng GlTransDetails lệch dấu THUẦN TÚY so với ApTransDetails/
 * ArTransDetails nguồn. Xem chi tiết ở GlSignFixService/fixGlSign().
 */
@RestController
@RequestMapping("sign-convention-audit")
@RequiredArgsConstructor
@Tag(name = "Sign Convention Audit", description = "Rà soát chứng từ AP/AR/GL bị sai quy ước dấu Nợ/Có")
public class SignConventionAuditApi {

    private final GlSignFixService glSignFixService;
    private final ApPaymentSignFixService apPaymentSignFixService;

    @PostMapping("/fix-ap-outgoing-payment-sign")
    @ActionMapping(action = Permission.UPDATE)
    @Operation(summary = "Fix sign chứng từ thanh toán NCC (apDocType=3) bị đảo dấu cả chứng từ",
            description = "SỬA DỮ LIỆU: đảo dấu lại ApTransDetails của các chứng từ thanh toán nhà cung cấp " +
                    "(apDocType=3, postingType=1 - hạch toán bình thường) đang bị sai dấu cả chứng từ: dòng Nợ " +
                    "(recordType=1) đang âm -> trả về dương, và dòng Có (recordType=2) tương ứng trong CÙNG " +
                    "chứng từ đang dương -> trả về âm. KHÔNG tự sửa GL — với các chứng từ ĐÃ DUYỆT (transStage=" +
                    "approved), sau khi apply xong hãy gọi tiếp POST /sign-convention-audit/fix-gl-sign để đồng " +
                    "bộ nốt bên GL (xem approvedDocumentNumbersNeedingGlFix trong response). " +
                    "Mặc định dryRun=true (chỉ xem trước, không ghi DB) — phải truyền dryRun=false mới thực sự ghi.",
            tags = {"SignConventionAudit"})
    protected ResponseEntity fixApOutgoingPaymentSign(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @Parameter(description = "false = THỰC SỰ ghi DB. Mặc định true = chỉ xem trước, không ghi gì.")
            @RequestParam(value = "dryRun", required = false, defaultValue = "true") boolean dryRun,
            @Parameter(description = "Số dòng candidate tối đa trả về trong response (mặc định 200, tối đa 2000)")
            @RequestParam(value = "limit", required = false) Integer limit
    ) {
        try {
            return ResponseUtils.handlerSuccess(apPaymentSignFixService.apply(cid, uid, dryRun, limit));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/fix-gl-sign")
    @ActionMapping(action = Permission.UPDATE)
    @Operation(summary = "Fix GL sign mismatch vs AP/AR source",
            description = "SỬA DỮ LIỆU: đảo dấu lại các dòng GlTransDetails đang lệch dấu THUẦN TÚY " +
                    "(abs khớp AP/AR nguồn, chỉ trái dấu) cho khớp lại ApTransDetails/ArTransDetails, đồng thời " +
                    "recompute lại OffsettingAccountItem liên quan. KHÔNG đụng tới các dòng lệch cả số tiền. " +
                    "Mặc định dryRun=true (chỉ xem trước, không ghi DB) — phải truyền dryRun=false mới thực sự ghi.",
            tags = {"SignConventionAudit"})
    protected ResponseEntity fixGlSign(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @Parameter(description = "yyyy-MM-dd, để trống = không giới hạn từ đầu")
            @RequestParam(value = "fromDate", required = false) String fromDate,
            @Parameter(description = "yyyy-MM-dd, để trống = không giới hạn đến cuối")
            @RequestParam(value = "toDate", required = false) String toDate,
            @Parameter(description = "false = THỰC SỰ ghi DB. Mặc định true = chỉ xem trước, không ghi gì.")
            @RequestParam(value = "dryRun", required = false, defaultValue = "true") boolean dryRun,
            @Parameter(description = "Số dòng candidate tối đa trả về trong response (mặc định 200, tối đa 2000)")
            @RequestParam(value = "limit", required = false) Integer limit
    ) {
        try {
            Instant fromDateInstant = fromDate == null ? null : normalizeFromDate(DateTimeUtils.convertStringToInstant(fromDate));
            Instant toDateInstant = toDate == null ? null : normalizeToDateExclusive(DateTimeUtils.convertStringToInstant(toDate));
            return ResponseUtils.handlerSuccess(glSignFixService.apply(cid, uid, fromDateInstant, toDateInstant, dryRun, limit));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }
}

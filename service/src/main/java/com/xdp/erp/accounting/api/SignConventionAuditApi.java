package com.xdp.erp.accounting.api;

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

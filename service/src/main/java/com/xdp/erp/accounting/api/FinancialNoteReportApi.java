package com.xdp.erp.accounting.api;

import com.xdp.erp.accounting.dto.request.SaveFinancialNoteTabRequest;
import com.xdp.erp.accounting.service.FinancialNoteReportService;
import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.policy.utils.Permission;
import io.swagger.v3.oas.annotations.Parameter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("financial-note-report")
@RequiredArgsConstructor
public class FinancialNoteReportApi {

    private final FinancialNoteReportService financialNoteReportService;

    /**
     * Lấy dữ liệu 1 tab của Thuyết minh báo cáo tài chính (TMBCTC).
     * Mặc định ưu tiên giá trị đã lưu theo năm/sổ kế toán trong DB; nếu chưa có thì tính từ công thức MD.
     * Khi reloadFromConfig = true: bỏ qua DB, tính lại toàn bộ từ cấu hình MD để xem trước (không lưu DB).
     */
    @GetMapping("/tab")
    @ActionMapping(action = Permission.VIEW)
    protected ResponseEntity getTab(
            @Parameter(description = "Id of Company") @RequestHeader Long cid,
            @Parameter(description = "Id of User") @RequestHeader String uid,
            @RequestParam Long fiscalYearId,
            @RequestParam Long sobId,
            @RequestParam String tabCode,
            @RequestParam(required = false, defaultValue = "false") boolean reloadFromConfig) {
        try {
            return ResponseUtils.handlerSuccess(
                    financialNoteReportService.getTabReport(cid, uid, fiscalYearId, sobId, tabCode, reloadFromConfig));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    /**
     * Lưu dữ liệu các dòng CHI_TIET của 1 tab TMBCTC theo năm và sổ kế toán.
     */
    @PostMapping("/tab/save")
    @ActionMapping(action = Permission.CREATE)
    protected ResponseEntity saveTab(
            @Parameter(description = "Id of Company") @RequestHeader Long cid,
            @Parameter(description = "Id of User") @RequestHeader String uid,
            @RequestBody SaveFinancialNoteTabRequest request) {
        try {
            return ResponseUtils.handlerSuccess(
                    financialNoteReportService.saveTabReport(cid, uid, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }
}

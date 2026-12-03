package com.xdp.erp.accounting.api;

import com.xdp.erp.accounting.dto.request.TaxConfigDTO;
import com.xdp.erp.accounting.service.FinancialStatementReportService;
import com.xdp.erp.accounting.service.TaxObligationReportService;
import com.xdp.erp.accounting.service.TaxReportConfigService;
import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.policy.utils.Permission;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;

import com.xdp.erp.accounting.utils.DateTimeUtils;

@RestController
@RequestMapping("tax-report-config")
@RequiredArgsConstructor
public class TaxReportConfigApi {

    private final TaxReportConfigService taxReportConfigService;
    private final TaxObligationReportService taxObligationReportService;
    private final FinancialStatementReportService financialStatementReportService;
    /**
     * Danh sách tất cả báo cáo (màn hình danh mục ngoài).
     */
    @GetMapping
    @ActionMapping(action = Permission.VIEW)
    protected ResponseEntity getList(
            @Parameter(description = "Id of Company") @RequestHeader Long cid,
            @Parameter(description = "Id of User") @RequestHeader String uid) {
        try {
            return ResponseUtils.handlerSuccess(taxReportConfigService.listAll(cid));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    /**
     * Lưu toàn bộ cấu hình chi tiêu cho 1 báo cáo.
     * Xóa dữ liệu cũ rồi insert lại toàn bộ.
     */
    @PostMapping("/save")
    @ActionMapping(action = Permission.CREATE)
    protected ResponseEntity save(
            @Parameter(description = "Id of Company") @RequestHeader Long cid,
            @Parameter(description = "Id of User") @RequestHeader String uid,
            @RequestBody TaxConfigDTO request) {
        try {
            taxReportConfigService.saveConfig(cid, uid, request);
            return ResponseUtils.handlerSuccess(Boolean.TRUE);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    /**
     * Báo cáo tình hình thực hiện nghĩa vụ với nhà nước.
     */
    @GetMapping("/{reportCode}/report")
    @ActionMapping(action = Permission.VIEW)
    protected ResponseEntity getReport(
            @Parameter(description = "Id of Company") @RequestHeader Long cid,
            @Parameter(description = "Id of User") @RequestHeader String uid,
            @PathVariable String reportCode,
            @Parameter(description = "from Date") @RequestParam String fromDate,
            @Parameter(description = "to Date") @RequestParam String toDate,
            @Parameter(description = "Sob") @RequestParam(required = false) Long sobId,
            @Parameter(description = "search") @RequestParam(required = false, defaultValue = "") String search) {
        try {
            Instant fromDateInstant = DateTimeUtils.convertStringToInstant(fromDate);
            Instant toDateInstant = DateTimeUtils.convertStringToInstant(toDate);
            return ResponseUtils.handlerSuccess(
                    taxObligationReportService.getReport(cid, uid, reportCode, fromDateInstant, toDateInstant, sobId));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }


    /**
     * Xuất excel Báo cáo tình hình thực hiện nghĩa vụ với nhà nước.
     * Xử lý tương tự gl-report/statement-income/export-data.
     */
    @PostMapping("/{reportCode}/report/export-data")
    @ActionMapping(action = Permission.VIEW)
    protected ResponseEntity<?> exportReport(
            @Parameter(description = "Id of Company") @RequestHeader Long cid,
            @Parameter(description = "Id of User") @RequestHeader String uid,
            @PathVariable String reportCode,
            @Parameter(description = "Param File") @RequestPart(value = "file", required = false) MultipartFile file,
            @Parameter(description = "Param Json Data") @RequestPart(value = "jsonData") String jsonData) {
        try {
            return taxObligationReportService.exportReport(cid, uid, reportCode, file, jsonData);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }


    /**
     * Bảng cân đối kế toán (Balance Sheet).
     */
    @GetMapping("/{reportCode}/balance-sheet/realtime")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Balance sheet calculated from realtime GL postings (P1)")
    protected ResponseEntity getBalanceSheet(
            @Parameter(description = "Id of Company") @RequestHeader Long cid,
            @Parameter(description = "Id of User") @RequestHeader String uid,
            @PathVariable String reportCode,
            @Parameter(description = "Từ kỳ (năm nay)") @RequestParam Long fromPeriodId,
            @Parameter(description = "Đến kỳ (năm nay)") @RequestParam Long toPeriodId,
            @Parameter(description = "Sob") @RequestParam(required = false) Long sobId) {
        try {
            return ResponseUtils.handlerSuccess(
                    financialStatementReportService.getReport(cid, uid, reportCode, fromPeriodId, toPeriodId, sobId));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/{reportCode}/balance-sheet")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Balance sheet from offsetting account history; no realtime GL calculation")
    protected ResponseEntity getBalanceSheetFromHistory(
            @RequestHeader Long cid,
            @RequestHeader String uid,
            @PathVariable String reportCode,
            @RequestParam Long fromPeriodId,
            @RequestParam Long toPeriodId,
            @RequestParam(required = false) Long sobId) {
        try {
            return ResponseUtils.handlerSuccess(financialStatementReportService.getReportFromHistory(
                    cid, uid, reportCode, fromPeriodId, toPeriodId, sobId));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    /**
     * Xuất excel Bảng cân đối kế toán (Balance Sheet).
     */
    @PostMapping("/{reportCode}/balance-sheet/export-data")
    @ActionMapping(action = Permission.VIEW)
    protected ResponseEntity<?> exportBalanceSheet(
            @Parameter(description = "Id of Company") @RequestHeader Long cid,
            @Parameter(description = "Id of User") @RequestHeader String uid,
            @PathVariable String reportCode,
            @Parameter(description = "Param File") @RequestPart(value = "file", required = false) MultipartFile file,
            @Parameter(description = "Param Json Data") @RequestPart(value = "jsonData") String jsonData) {
        try {
            return financialStatementReportService.exportBalanceSheet(cid, uid, reportCode, file, jsonData);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    /**
     * Báo cáo kết quả hoạt động kinh doanh (Income Statement).
     * Cột "Năm nay"    = giá trị từ fromPeriodId đến toPeriodId.
     * Cột "Năm trước"  = giá trị từ prevFromPeriodId đến prevToPeriodId.
     * Cả 4 kỳ do người dùng chọn trực tiếp — không tự động suy luận năm trước.
     */
    @GetMapping("/{reportCode}/income-statement")
    @ActionMapping(action = Permission.VIEW)
    protected ResponseEntity getIncomeStatement(
            @Parameter(description = "Id of Company") @RequestHeader Long cid,
            @Parameter(description = "Id of User") @RequestHeader String uid,
            @PathVariable String reportCode,
            @Parameter(description = "Từ kỳ — năm nay")    @RequestParam(required = false) Long fromPeriodId,
            @Parameter(description = "Đến kỳ — năm nay")   @RequestParam(required = false) Long toPeriodId,
            @Parameter(description = "Từ kỳ — năm trước")  @RequestParam(required = false) Long prevFromPeriodId,
            @Parameter(description = "Đến kỳ — năm trước") @RequestParam(required = false) Long prevToPeriodId,
            @Parameter(description = "Sob") @RequestParam(required = false) Long sobId,
            @Parameter(description = "Sob — năm trước") @RequestParam(required = false) Long prevSobId) {
        try {
            return ResponseUtils.handlerSuccess(
                    financialStatementReportService.getReportV2(
                            cid, uid, reportCode,
                            fromPeriodId, toPeriodId,
                            prevFromPeriodId, prevToPeriodId,
                            sobId, prevSobId));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }


    /**
     * Xuất excel Báo cáo kết quả hoạt động kinh doanh (Income Statement).
     */
    @PostMapping("/{reportCode}/income-statement/export-data")
    @ActionMapping(action = Permission.VIEW)
    protected ResponseEntity<?> exportIncomeStatement(
            @Parameter(description = "Id of Company") @RequestHeader Long cid,
            @Parameter(description = "Id of User") @RequestHeader String uid,
            @PathVariable String reportCode,
            @Parameter(description = "Param File") @RequestPart(value = "file", required = false) MultipartFile file,
            @Parameter(description = "Param Json Data") @RequestPart(value = "jsonData") String jsonData) {
        try {
            return financialStatementReportService.exportIncomeStatement(cid, uid, reportCode, file, jsonData);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }


    /**
     * Lấy toàn bộ cấu hình chi tiêu của 1 báo cáo theo mã báo cáo.
     */
    @GetMapping("/{reportCode}")
    @ActionMapping(action = Permission.VIEW)
    protected ResponseEntity getByReportCode(
            @Parameter(description = "Id of Company") @RequestHeader Long cid,
            @Parameter(description = "Id of User") @RequestHeader String uid,
            @PathVariable String reportCode) {
        try {
            return ResponseUtils.handlerSuccess(taxReportConfigService.getByReportCode(cid, uid, reportCode));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }


}

package com.xdp.erp.accounting.new_feature.api;

import com.xdp.erp.accounting.new_feature.dto.request.CashflowReportFilterReq;
import com.xdp.erp.accounting.new_feature.dto.response.CashflowReportMatrixResponse;
import com.xdp.erp.accounting.new_feature.service.CashflowReportExcelExportService;
import com.xdp.erp.accounting.new_feature.service.CashflowReportService;
import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.policy.utils.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping({"/cashflow-report", "/cashflow-forecast/report"})
@RequiredArgsConstructor
@Tag(name = "Cashflow Report API", description = "Báo cáo Dòng tiền (Dự báo vs Thực tế đa kỳ)")
public class CashflowReportApi {

    private final CashflowReportService reportService;
    private final CashflowReportExcelExportService exportService;

    @PostMapping(value = {"", "/matrix"})
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Lấy dữ liệu Báo cáo Dòng tiền Ma trận đa kỳ (Dự báo vs Thực tế)")
    public ResponseEntity<?> getReport(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @RequestBody(required = false) @Valid CashflowReportFilterReq req) {
        try {
            if (req == null) {
                req = new CashflowReportFilterReq();
            }
            CashflowReportMatrixResponse response = reportService.generateReport(cid, uid, req);
            return ResponseUtils.handlerSuccess(response);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping(value = {"/snapshot", "/matrix/snapshot"})
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Lấy dữ liệu Báo cáo Dòng tiền Ma trận từ Snapshot lịch sử (phục vụ đối soát/so sánh)")
    public ResponseEntity<?> getReportFromSnapshot(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @RequestBody(required = false) @Valid CashflowReportFilterReq req) {
        try {
            if (req == null) {
                req = new CashflowReportFilterReq();
            }
            CashflowReportMatrixResponse response = reportService.generateReportFromSnapshot(cid, uid, req);
            return ResponseUtils.handlerSuccess(response);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping(value = {"/export-data", "/export-excel"}, consumes = {"multipart/form-data"})
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "Xuất Excel Báo cáo Dòng tiền (Multipart File & JSON data)",
            description = "Xuất Excel Báo cáo Dòng tiền (Multipart File & JSON data)"
    )
    public ResponseEntity<?> exportExcel(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @RequestPart(value = "file", required = false) MultipartFile file,
            @RequestPart(value = "jsonData", required = false) String jsonData) {
        try {
            return exportService.exportReportExcel(cid, uid, file, jsonData, null);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping(value = {"/export-data", "/export-excel"}, consumes = {"application/json"})
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "Xuất Excel Báo cáo Dòng tiền (JSON body)",
            description = "Xuất Excel Báo cáo Dòng tiền qua JSON body"
    )
    public ResponseEntity<?> exportExcelJson(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @RequestBody(required = false) CashflowReportFilterReq req) {
        try {
            return exportService.exportReportExcel(cid, uid, null, null, req);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping(value = {"/export-excel/snapshot", "/snapshot/export-excel"}, consumes = {"multipart/form-data"})
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "Xuất Excel Báo cáo Dòng tiền từ Snapshot lịch sử (Multipart File & JSON data)",
            description = "Xuất Excel Báo cáo Dòng tiền từ Snapshot lịch sử (Multipart File & JSON data) phục vụ đối soát/so sánh"
    )
    public ResponseEntity<?> exportSnapshotExcel(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @RequestPart(value = "file", required = false) MultipartFile file,
            @RequestPart(value = "jsonData", required = false) String jsonData) {
        try {
            return exportService.exportReportSnapshotExcel(cid, uid, file, jsonData, null);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping(value = {"/export-excel/snapshot", "/snapshot/export-excel"}, consumes = {"application/json"})
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "Xuất Excel Báo cáo Dòng tiền từ Snapshot lịch sử (JSON body)",
            description = "Xuất Excel Báo cáo Dòng tiền từ Snapshot lịch sử qua JSON body"
    )
    public ResponseEntity<?> exportSnapshotExcelJson(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @RequestBody(required = false) CashflowReportFilterReq req) {
        try {
            return exportService.exportReportSnapshotExcel(cid, uid, null, null, req);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }
}

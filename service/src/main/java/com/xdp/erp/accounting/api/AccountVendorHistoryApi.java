package com.xdp.erp.accounting.api;

import com.xdp.erp.accounting.request.ListTrialBalanceReq;
import com.xdp.erp.accounting.request.RebuildAccountVendorHistoryRequest;
import com.xdp.erp.accounting.request.ReportExportRequest;
import com.xdp.erp.accounting.model.AccountPartnerCurrencyHistory;
import com.xdp.erp.accounting.service.AccountVendorHistoryService;
import com.xdp.erp.accounting.service.PartnerCurrencyHistoryService;
import com.xdp.erp.accounting.service.export.APAccountVendorHistoryService;
import com.xdp.erp.accounting.utils.ReportExcelExporter;
import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.policy.utils.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("account-vendor-history")
@RequiredArgsConstructor
@Tag(name = "AccountVendorHistoryAPI", description = "Account Vendor History API")
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AccountVendorHistoryApi {

    private final AccountVendorHistoryService service;
    private final APAccountVendorHistoryService apService;
    private final PartnerCurrencyHistoryService partnerCurrencyHistoryService;

    @PostMapping("/list-trial-balance")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "List by Trial Balance Report"
            , description = "List by Trial Balance Report"
            , tags = {"AccountVendortHistory"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity listTrialBalance(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody ListTrialBalanceReq request
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.listTrialBalanceV2(cid, uid, request.getVendorIds(), request.getAccountIds(), request.getFromDate(), request.getToDate(), request.getSobId()));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/re-update-account-vendor-history")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Re Update Account Vendor History"
            , description = "Re Update Account Vendor History"
            , tags = {"AccountVendorHistory"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity reUpdateAccountVendorHistory(
            @RequestParam(value = "vendorIds", required = false, defaultValue = "0") String vendorIds
            , @RequestParam(value = "accountIds", required = false, defaultValue = "0") String accountIds
            , @RequestParam(value = "periodIds", required = false, defaultValue = "0") String periodIds
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.reUpdateAccountVendorHistory(periodIds, vendorIds, accountIds));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/rebuild-account-vendor-history")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Rebuild/reconcile AccountVendorHistory"
            , description = "Quét toàn bộ kỳ của các accountIds/vendorIds (0 = tất cả) trong công ty cid, " +
            "đối chiếu với ApTransHeader/ApTransDetails hiện tại rồi thêm bản ghi thiếu, sửa bản ghi sai, " +
            "xoá (soft-delete) bản ghi thừa còn sót lại do periodId cũ bị sai, sau đó tính lại chuỗi số dư luỹ kế. " +
            "dryRun=true (mặc định) chỉ trả về preview, không ghi DB."
            , tags = {"AccountVendorHistory"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity rebuildAccountVendorHistory(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody(required = false) RebuildAccountVendorHistoryRequest request
    ) {
        try {
            RebuildAccountVendorHistoryRequest req = request != null ? request : RebuildAccountVendorHistoryRequest.builder().build();
            Boolean dryRun = req.getDryRun() == null || req.getDryRun();
            return ResponseUtils.handlerSuccess(service.rebuildAccountVendorHistory(cid, uid, req.getAccountIds(), req.getVendorIds(), dryRun));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/rebuild-currency-history")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Rebuild số dư công nợ phải trả theo loại tiền"
            , description = "Tính lại account_partner_currency_history (nhà cung cấp) cho các accountIds/vendorIds (rỗng = tất cả) " +
            "trong công ty cid từ ApTransHeader/ApTransDetails đã duyệt — nguồn số dư đầu kỳ của Sổ chi tiết công nợ phải trả theo ngoại tệ. " +
            "Chạy 1 lần để khởi tạo dữ liệu; sau đó bảng tự cập nhật khi duyệt/hủy chứng từ. dryRun=true (mặc định) chỉ trả về số lượng, không ghi DB."
            , tags = {"AccountVendorHistory"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity rebuildCurrencyHistory(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody(required = false) RebuildAccountVendorHistoryRequest request
    ) {
        try {
            RebuildAccountVendorHistoryRequest req = request != null ? request : RebuildAccountVendorHistoryRequest.builder().build();
            Boolean dryRun = req.getDryRun() == null || req.getDryRun();
            return ResponseUtils.handlerSuccess(partnerCurrencyHistoryService.rebuild(cid, uid,
                    AccountPartnerCurrencyHistory.PARTNER_TYPE_VENDOR, req.getAccountIds(), req.getVendorIds(), dryRun));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("list-trial-balance/export-data")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_AP - List By Trial Balance Report - Export Data",
            description = "ERP_AP - List By Trial Balance Report - Export Data",
            tags = {"AccountVendorHistoryAPI"}
    )
    @Parameter(
            in = ParameterIn.HEADER,
            description = "Addition Key to bypass authen",
            name = "key",
            schema = @Schema(implementation = String.class)
    )
    ResponseEntity<?> exportDataTrialBalance(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @Parameter(description = "Param File") @RequestPart(value = "file", required = false) MultipartFile file,
            @Parameter(description = "Param Json Data") @RequestPart(value = "jsonData") String jsonData) {
        try {
            return apService.exportDataTrialBalance(cid, uid, file, jsonData);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    private final ReportExcelExporter exporter = new ReportExcelExporter();
    @PostMapping(value = "list-trial-balance/export-data-v2", produces = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_AP - List By Trial Balance Report - Export Data v2",
            description = "ERP_AP - List By Trial Balance Report - Export Data",
            tags = {"AccountVendorHistoryAPI"}
    )
    public ResponseEntity<byte[]> exportExcel(@RequestBody ReportExportRequest req) throws Exception {
        byte[] bytes = exporter.export(req);

        String fileName = "report.xlsx";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + fileName + "\"")
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(bytes);
    }

    @PostMapping("list-trial-balance/export-data-detail")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_AP - List By Trial Balance Report - Export Data Detail",
            description = "ERP_AP - List By Trial Balance Report - Export Data Detail",
            tags = {"AccountVendorHistoryAPI"}
    )
    public ResponseEntity<?> exportDataDetail(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @Parameter(description = "Param File") @RequestPart(value = "file", required = false) MultipartFile file,
            @Parameter(description = "Param Json Data") @RequestPart(value = "jsonData") String jsonData) {
        try {
            return apService.exportDataDetail(cid, uid, file, jsonData);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

}

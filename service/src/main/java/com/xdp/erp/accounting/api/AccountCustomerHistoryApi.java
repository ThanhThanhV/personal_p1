package com.xdp.erp.accounting.api;

import com.xdp.erp.accounting.request.RebuildAccountCustomerHistoryRequest;
import com.xdp.erp.accounting.request.TrialBalanceReport2Request;
import com.xdp.erp.accounting.model.AccountPartnerCurrencyHistory;
import com.xdp.erp.accounting.service.AccountCustomerHistoryService;
import com.xdp.erp.accounting.service.PartnerCurrencyHistoryService;
import com.xdp.erp.accounting.service.export.ARAccountCustomerHistoryService;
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
import org.springframework.web.multipart.MultipartFile;

import static com.xdp.erp.accounting.utils.DateTimeUtils.normalizeFromDate;
import static com.xdp.erp.accounting.utils.DateTimeUtils.normalizeToDateExclusive;

@RestController
@RequestMapping("account-customer-history")
@RequiredArgsConstructor
@Tag(name = "AccountCustomerHistoryAPI", description = "Account Customer History API")
public class AccountCustomerHistoryApi {

    private final AccountCustomerHistoryService service;

    private final ARAccountCustomerHistoryService arService;

    private final PartnerCurrencyHistoryService partnerCurrencyHistoryService;

    @GetMapping("/end-balance-credit-management")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Get End Balance Credit Management by CustomerId"
            , description = "Get End Balance Credit Management by CustomerId"
            , tags = { "AccountCustomerHistory" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getEndBalanceCreditManagement(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @Parameter(description = "CustomerId") @RequestParam Long customerId
    ){
        try {
            return ResponseUtils.handlerSuccess(service.getEndBalanceCreditManagement(cid, uid, customerId));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/list-trial-balance")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "List by Trial Balance Report"
            , description = "List by Trial Balance Report"
            , tags = { "AccountCustomerHistory"  }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity listTrialBalance(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody TrialBalanceReport2Request request
    ) {
        try{
            return ResponseUtils.handlerSuccess(service.listTrialBalanceV2(
                    cid, uid, request.getCustomerIds(),
                    request.getAccountIds(),
                    normalizeFromDate(request.getFromDate()),
                    normalizeToDateExclusive(request.getToDate()),
                    request.getSobId()));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/debt-reconciliation")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Customer Debt Reconciliation Report"
            , description = "Báo cáo Biên bản đối chiếu công nợ khách hàng"
            , tags = { "AccountCustomerHistory" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity listDebtReconciliation(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody TrialBalanceReport2Request request
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.listDebtReconciliation(
                    cid, uid, request.getCustomerIds(),
                    request.getAccountIds(),
                    request.getFromDate(),
                    request.getToDate()));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/re-update-account-customer-history")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Re Update Account Customer History"
            , description = "Re Update Account Customer History"
            , tags = { "AccountCustomerHistory" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity reUpdateAccountCustomerHistory(
            @RequestParam(value = "customerIds", required = false, defaultValue = "0") String customerIds
            , @RequestParam(value = "accountIds", required = false, defaultValue = "0") String accountIds
            , @RequestParam(value = "periodIds", required = false, defaultValue = "0") String periodIds
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.reUpdateAccountCustomerHistory(periodIds, customerIds, accountIds));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/rebuild-account-customer-history")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Rebuild/reconcile AccountCustomerHistory"
            , description = "Quét toàn bộ kỳ của các accountIds/customerIds (0 = tất cả) trong công ty cid, " +
            "đối chiếu với ArTransHeader/ArTransDetails hiện tại rồi thêm bản ghi thiếu, sửa bản ghi sai, " +
            "xoá (soft-delete) bản ghi thừa còn sót lại do periodId cũ bị sai, sau đó tính lại chuỗi số dư luỹ kế. " +
            "dryRun=true (mặc định) chỉ trả về preview, không ghi DB."
            , tags = { "AccountCustomerHistory" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity rebuildAccountCustomerHistory(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody(required = false) RebuildAccountCustomerHistoryRequest request
    ) {
        try {
            RebuildAccountCustomerHistoryRequest req = request != null ? request : RebuildAccountCustomerHistoryRequest.builder().build();
            Boolean dryRun = req.getDryRun() == null || req.getDryRun();
            return ResponseUtils.handlerSuccess(service.rebuildAccountCustomerHistory(cid, uid, req.getAccountIds(), req.getCustomerIds(), dryRun));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/rebuild-currency-history")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Rebuild số dư công nợ phải thu theo loại tiền"
            , description = "Tính lại account_partner_currency_history (khách hàng) cho các accountIds/customerIds (rỗng = tất cả) " +
            "trong công ty cid từ ArTransHeader/ArTransDetails đã duyệt — nguồn số dư đầu kỳ của Sổ chi tiết công nợ phải thu theo ngoại tệ. " +
            "Chạy 1 lần để khởi tạo dữ liệu; sau đó bảng tự cập nhật khi duyệt/hủy chứng từ. dryRun=true (mặc định) chỉ trả về số lượng, không ghi DB."
            , tags = { "AccountCustomerHistory" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity rebuildCurrencyHistory(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody(required = false) RebuildAccountCustomerHistoryRequest request
    ) {
        try {
            RebuildAccountCustomerHistoryRequest req = request != null ? request : RebuildAccountCustomerHistoryRequest.builder().build();
            Boolean dryRun = req.getDryRun() == null || req.getDryRun();
            return ResponseUtils.handlerSuccess(partnerCurrencyHistoryService.rebuild(cid, uid,
                    AccountPartnerCurrencyHistory.PARTNER_TYPE_CUSTOMER, req.getAccountIds(), req.getCustomerIds(), dryRun));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }


//    @PostMapping("list-trial-balance/export")
//    @ActionMapping(action = Permission.VIEW)
//    @Operation(summary = "export data "
//            , description = "export data "
//            , tags = { "GL" }
//    )
//    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
//            , schema = @Schema(implementation = String.class))
//    protected ResponseEntity exportTrialBalance(
//            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
//            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
//            , @Parameter(description = "accountIds") @RequestParam String accountIds
//            , @RequestParam(value = "customerIds", required = false, defaultValue = "0") String customerIds
//            , @RequestParam(value = "fromDate", required = false) Instant fromDate
//            , @RequestParam(value = "toDate", required = false) Instant toDate
//            , @RequestParam(value = "file", required = false) MultipartFile file
//            , @RequestParam(value = "type") String type
//    ) {
//        try {
//
//            return (ResponseEntity) service.ExportTrialBalance(cid, uid,customerIds,accountIds,fromDate,toDate,file,type);
//        } catch (Exception ex) {
//            return ResponseUtils.handlerException(ex);
//        }
//    }

    @PostMapping("list-trial-balance/export-data")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_AR - List By Trial Balance Report - Export Data",
            description = "ERP_AR - List By Trial Balance Report - Export Data",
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
            return arService.exportDataTrialBalance(cid, uid, file, jsonData);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("list-trial-balance/export-data-detail")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_AR - List By Trial Balance Report - Export Data Detail",
            description = "ERP_AR - List By Trial Balance Report - Export Data Detail",
            tags = {"AccountCustomerHistoryAPI"}
    )
    @Parameter(
            in = ParameterIn.HEADER,
            description = "Addition Key to bypass authen",
            name = "key",
            schema = @Schema(implementation = String.class)
    )
    ResponseEntity<?> exportDataTrialBalanceDetail(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @Parameter(description = "Param File") @RequestPart(value = "file", required = false) MultipartFile file,
            @Parameter(description = "Param Json Data") @RequestPart(value = "jsonData") String jsonData) {
        try {
            return arService.exportDataTrialBalanceDetail(cid, uid, file, jsonData);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

}

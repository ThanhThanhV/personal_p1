package com.xdp.erp.accounting.api;

import com.xdp.erp.accounting.dto.ReportProfitAnalysisReqDTO;
import com.xdp.erp.accounting.request.ProfitLossRequest;
import com.xdp.erp.accounting.request.ReportAssetDeprReq;

import com.xdp.erp.accounting.request.ToolAllocationReportRequest;
import com.xdp.erp.accounting.request.export.ReportRequest;
import com.xdp.erp.accounting.service.*;
import com.xdp.erp.accounting.service.ReportDetailAccountService;
import com.xdp.erp.accounting.service.export.*;
import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.policy.utils.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static com.xdp.erp.accounting.utils.DateTimeUtils.normalizeFromDate;
import static com.xdp.erp.accounting.utils.DateTimeUtils.normalizeToDateExclusive;

@RestController
@RequestMapping("gl-report")
@RequiredArgsConstructor
@Tag(name = "GL Report API", description = "GLReportAPI")
public class ReportApi {

    private final TrialBalanceService service;
    private final BalanceSheetReportService balanceSheetService;
    private final StatementIncomeReportService statementIncomeService;
    private final ReportDetailAccountService reportDetailAccountService;
    private final ReportDetailAccountServiceV2 reportDetailAccountServiceV2;
    private final ReportCashFlowService reportCashFlowService;
    private final ReportAssetDeprService reportAssetDeprService;

    private final GLTrialBalanceService glService;
    private final GLBalanceSheetService glBalanceSheetService;
    private final GLStatementIncomeService glStatementIncomeService;
    private final GLCashFlowService glCashFlowService;

    @GetMapping("/trial-balance")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View trial balance "
            , description = "View report trial-balance "
            , tags = {"TransactionItem"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getTrialBalance(@Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
                                             @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
                                             @RequestParam Long fiscalYearId,
                                             @RequestParam(value = "fromPeriod") Long fromPeriod,
                                             @RequestParam(value = "toPeriod") Long toPeriod,
                                             @RequestParam(value = "sobId") Long sobId,
                                             @RequestParam(value = "reportId", defaultValue = "0") Long reportId,
                                             @RequestParam(value = "search", defaultValue = "") String search,
                                             @RequestParam(value = "level") Integer level,
                                             @RequestParam(value = "accountIds", required = false) String accountIds
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.reportTrialBalance(cid, uid, fiscalYearId, fromPeriod, toPeriod, sobId, reportId, search, level, accountIds));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/reconcile-tool-allocation-with-ledger")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View trial balance "
            , description = "View report trial-balance "
            , tags = {"TransactionItem"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity reconcileToolAllocationWithLedger(@Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
                                             @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
                                             @RequestBody ToolAllocationReportRequest request
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.reconcileToolAllocationWithLedger(cid, uid, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/balance-sheet")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View balance sheet"
            , description = "View report balance sheet"
            , tags = {"TransactionItem"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getBalanceSheetReport(@Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
                                                   @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
                                                   @RequestParam Long fiscalYearId,
                                                   @RequestParam(value = "fromPeriod") Long fromPeriod,
                                                   @RequestParam(value = "toPeriod") Long toPeriod,
                                                   @RequestParam(value = "reportId") Long reportId
    ) {
        try {
            return ResponseUtils.handlerSuccess(balanceSheetService.reportBalanceSheet(cid, uid, fiscalYearId, fromPeriod, toPeriod, reportId));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/statement-income")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View statement income "
            , description = "View report View statement income "
            , tags = {"TransactionItem"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getStatementIncomeReport(@Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
                                                      @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
                                                      @RequestParam(value = "thisFiscalYearId") Long thisFiscalYearId,
                                                      @RequestParam(value = "fromPeriodThisYear") Long fromPeriodThisYear,
                                                      @RequestParam(value = "toPeriodThisYear") Long toPeriodThisYear,
                                                      @RequestParam(value = "prevFiscalYearId", required = false) Long prevFiscalYearId,
                                                      @RequestParam(value = "fromPeriodPrevYear", required = false) Long fromPeriodPrevYear,
                                                      @RequestParam(value = "toPeriodPrevYear", required = false) Long toPeriodPrevYear,
                                                      @RequestParam(value = "reportId") Long reportId
    ) {
        try {
            return ResponseUtils.handlerSuccess(statementIncomeService.reportStatementIncome(cid, uid, reportId,
                    thisFiscalYearId, fromPeriodThisYear, toPeriodThisYear,
                    prevFiscalYearId, fromPeriodPrevYear, toPeriodPrevYear));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/report-detail-account")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View report detail account"
            , description = "View report detail account"
            , tags = {"Report detail account"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getDetailReportAccount(@Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
                                                    @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
                                                    @RequestParam(value = "fromDate") String fromDate,
                                                    @RequestParam(value = "toDate") String toDate,
                                                    @RequestParam(value = "accountId") Long accountId,
                                                    @RequestParam(value = "accountIdOffset", required = false) Long accountIdOffset,
                                                    @RequestParam(value = "search", required = false) String search
    ) {
        try {
            Instant fromDateInstant = reportDetailAccountService.convertStringToInstant(fromDate);
            Instant toDateInstant = reportDetailAccountService.convertStringToInstant(toDate);
            return ResponseUtils.handlerSuccess(reportDetailAccountService.reportDetailAccount(cid, uid,
                    normalizeFromDate(fromDateInstant), normalizeToDateExclusive(toDateInstant), accountId, accountIdOffset, search));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/report-detail-accounts")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_GL - Report Detail Accounts - View Report",
            description = "ERP_GL - Report Detail Accounts - View Report",
            tags = {"GLReportAPI"}
    )
    @Parameter(
            in = ParameterIn.HEADER,
            description = "Addition Key to bypass authen", name = "key",
            schema = @Schema(implementation = String.class)
    )
    ResponseEntity<?> getDetailReportAccounts(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @Parameter(description = "Payload Request") @RequestBody ReportRequest request) {
        try {
            return ResponseUtils.handlerSuccess(reportDetailAccountServiceV2.reportDetailAccounts(cid, uid, request));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/report-cash-flow-direct")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View report cash flow direct"
            , description = "View report cash flow direct"
            , tags = {"Report cash flow direct"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getCashFlow(@Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
                                         @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
                                         @RequestParam(value = "thisFiscalYearId") Long thisFiscalYearId,
                                         @RequestParam(value = "fromPeriodThisYear") Long fromPeriodThisYear,
                                         @RequestParam(value = "toPeriodThisYear") Long toPeriodThisYear,
                                         @RequestParam(value = "prevFiscalYearId", required = false) Long prevFiscalYearId,
                                         @RequestParam(value = "fromPeriodPrevYear", required = false) Long fromPeriodPrevYear,
                                         @RequestParam(value = "toPeriodPrevYear", required = false) Long toPeriodPrevYear,
                                         @RequestParam(value = "reportId") Long reportId
    ) {
        try {
            return ResponseUtils.handlerSuccess(reportCashFlowService.reportCashFlowService(cid, uid, reportId,
                    thisFiscalYearId, fromPeriodThisYear, toPeriodThisYear,
                    prevFiscalYearId, fromPeriodPrevYear, toPeriodPrevYear));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/report-cash-flow-indirect")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View report cash flow indirect"
            , description = "View report cash flow indirect"
            , tags = {"Report cash flow indirect"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getCashFlowIndirect(@Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
                                                 @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
                                                 @RequestParam(value = "thisFiscalYearId") Long thisFiscalYearId,
                                                 @RequestParam(value = "fromPeriodThisYear") Long fromPeriodThisYear,
                                                 @RequestParam(value = "toPeriodThisYear") Long toPeriodThisYear,
                                                 @RequestParam(value = "prevFiscalYearId", required = false) Long prevFiscalYearId,
                                                 @RequestParam(value = "fromPeriodPrevYear", required = false) Long fromPeriodPrevYear,
                                                 @RequestParam(value = "toPeriodPrevYear", required = false) Long toPeriodPrevYear,
                                                 @RequestParam(value = "reportId") Long reportId
    ) {
        try {
            return ResponseUtils.handlerSuccess(reportCashFlowService.reportCashFlowService(cid, uid, reportId,
                    thisFiscalYearId, fromPeriodThisYear, toPeriodThisYear,
                    prevFiscalYearId, fromPeriodPrevYear, toPeriodPrevYear));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/report-asset-depr")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View report detail account"
            , description = "View report detail account"
            , tags = {"Report detail account"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getReportAssetDepr(@Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
                                                @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
                                                @RequestParam(value = "search", defaultValue = "#") String search,
                                                @RequestParam(value = "branchIds", defaultValue = "") String branchIds,
                                                @RequestParam(value = "organizationIds", defaultValue = "") String organizationIds,
                                                @RequestParam(value = "groupIds", defaultValue = "") String groupIds,
                                                @RequestParam(value = "assetStatus", defaultValue = "") String assetStatus,
                                                @RequestParam(value = "assetTypes", defaultValue = "") String assetTypes,
                                                Pageable pageable,
                                                @RequestParam(value = "deprSituation", defaultValue = "") String deprSituation
    ) {
        try {
            return ResponseUtils.handlerSuccess(reportAssetDeprService.getReportAsset(cid, uid, search, branchIds, organizationIds, groupIds, assetStatus, assetTypes, pageable, deprSituation));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/report-asset-depr/print")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Export report detail account"
            , description = "Export report detail account"
            , tags = {"Asset report detail account"})
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity<?> printReportAssetDepr(@Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
                                                     @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
                                                     @RequestParam(value = "search", defaultValue = "#") String search,
                                                     @RequestParam(value = "branchIds", defaultValue = "") String branchIds,
                                                     @RequestParam(value = "organizationIds", defaultValue = "") String organizationIds,
                                                     @RequestParam(value = "groupIds", defaultValue = "") String groupIds,
                                                     @RequestParam(value = "assetStatus", defaultValue = "") String assetStatus,
                                                     @RequestParam(value = "assetTypes", defaultValue = "") String assetTypes,
                                                     @RequestPart(value = "file", required = false) MultipartFile file,
                                                     @RequestParam(value = "deprSituation", defaultValue = "") String deprSituation) {
        try {
            return reportAssetDeprService.exportDataReportAssetDepr(cid, uid, search, branchIds, organizationIds, groupIds, assetStatus, assetTypes, file, "pdf", deprSituation);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/report-asset-depr/export-data")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Export report detail account"
            , description = "Export report detail account"
            , tags = {"Asset report detail account"})
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity<?> exportDataReportAssetDepr(@Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
                                                          @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
                                                          @RequestParam(value = "search", defaultValue = "#") String search,
                                                          @RequestParam(value = "branchIds", defaultValue = "") String branchIds,
                                                          @RequestParam(value = "organizationIds", defaultValue = "") String organizationIds,
                                                          @RequestParam(value = "groupIds", defaultValue = "") String groupIds,
                                                          @RequestParam(value = "assetStatus", defaultValue = "") String assetStatus,
                                                          @RequestParam(value = "assetTypes", defaultValue = "") String assetTypes,
                                                          @RequestPart(value = "file", required = false) MultipartFile file,
                                                          @RequestParam(value = "deprSituation", defaultValue = "") String deprSituation) {
        try {
            return reportAssetDeprService.exportDataReportAssetDepr(cid, uid, search, branchIds, organizationIds, groupIds, assetStatus, assetTypes, file, "excel", deprSituation);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/report-allocation/export-data")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Export report detail account"
            , description = "Export report detail account"
            , tags = {"Asset report detail account"})
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity<?> exportDataReportAllocation(@Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
                                                           @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
                                                           @RequestParam(value = "search", defaultValue = "#") String search,
                                                           @RequestParam(value = "branchIds", defaultValue = "") String branchIds,
                                                           @RequestParam(value = "organizationIds", defaultValue = "") String organizationIds,
                                                           @RequestParam(value = "groupIds", defaultValue = "") String groupIds,
                                                           @RequestParam(value = "assetStatus", defaultValue = "") String assetStatus,
                                                           @RequestParam(value = "assetTypes", defaultValue = "") String assetTypes,
                                                           @RequestPart(value = "file", required = false) MultipartFile file,
                                                           @RequestParam(value = "deprSituation", defaultValue = "") String deprSituation) {
        try {
            return reportAssetDeprService.exportDataReportAssetDepr(cid, uid, search, branchIds, organizationIds, groupIds, assetStatus, assetTypes, file, "excel", deprSituation);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/report-fa-trans/{id}")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View report detail account"
            , description = "View report detail account"
            , tags = {"Report detail account"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getReportAssetDepr(@Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
                                                @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
                                                @Parameter(description = "Path Variable") @PathVariable(value = "id") Long assetId,
                                                @RequestParam(value = "funcType", defaultValue = "0") Integer funcType
    ) {
        try {
            return ResponseUtils.handlerSuccess(reportAssetDeprService.getReportFaTransByAssetId(cid, uid, assetId, funcType));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/report-fa-trans/{id}")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View report detail account"
            , description = "View report detail account"
            , tags = {"Report detail account"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getReportAssetDepr(@Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
                                                @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
                                                @Parameter(description = "Path Variable") @PathVariable(value = "id") Long assetId,
                                                @RequestBody Map<String, Object> req
    ) {
        try {
            return ResponseUtils.handlerSuccess(reportAssetDeprService.getReportFaTransByAssetIdAndFuncTypes(cid, uid, assetId, req));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/report-fa-trans")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View report detail account"
            , description = "View report detail account"
            , tags = {"Report detail account"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getReportAssetDepr(@Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
                                                @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
                                                @RequestBody ReportAssetDeprReq req
    ) {
        try {
            return ResponseUtils.handlerSuccess(reportAssetDeprService.getReportFaTransByAssetIdAndCreateDate(cid, uid, req));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/asset-card/{id}")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View asset card report (theo huong module assetAccounting)"
            , description = "Bao cao the tai san: thong tin dau the lay tu AssetAccounting (nguon chuan sau khi xay module assetAccounting), " +
            "lich su bien dong nguyen gia va khau hao theo nam. Report doc lap, khong dung chung logic voi report-fa-trans cu."
            , tags = {"Report detail account"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getAssetCardReport(@Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
                                                @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
                                                @Parameter(description = "Path Variable") @PathVariable(value = "id") Long assetId,
                                                @RequestParam(value = "funcTypes", required = false) List<Integer> funcTypes
    ) {
        try {
            return ResponseUtils.handlerSuccess(reportAssetDeprService.getAssetCardReport(cid, uid, assetId, funcTypes));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }


    @PostMapping("/trial-balance/export")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View trial balance "
            , description = "View report trial-balance "
            , tags = {"TransactionItem"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity ExportTrialBalance(@Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
                                                @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
                                                @RequestParam Long fiscalYearId,
                                                @RequestParam(value = "fromPeriod") Long fromPeriod,
                                                @RequestParam(value = "toPeriod") Long toPeriod,
                                                @RequestParam(value = "sobId") Long sobId,
                                                @RequestParam(value = "reportId", defaultValue = "0") Long reportId,
                                                @RequestParam(value = "search", defaultValue = "") String search,
                                                @RequestParam(value = "file", required = false) MultipartFile file,
                                                @RequestParam(value = "type") String type,
                                                @RequestParam(value = "level") Integer level,
                                                @RequestParam(value = "accountIds", required = false) String accountIds
    ) {
        try {

            return (ResponseEntity) service.ExportTrialBalance(cid, uid, fiscalYearId, fromPeriod, toPeriod, sobId, reportId, search, file, type, level, accountIds);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/balance-sheet/export")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View balance sheet"
            , description = "View report balance sheet"
            , tags = {"TransactionItem"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity exportBalanceSheetReport(@Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
                                                      @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
                                                      @RequestParam Long fiscalYearId,
                                                      @RequestParam(value = "fromPeriod") Long fromPeriod,
                                                      @RequestParam(value = "toPeriod") Long toPeriod,
                                                      @RequestParam(value = "reportId") Long reportId,
                                                      @RequestParam(value = "file", required = false) MultipartFile file,
                                                      @RequestParam(value = "type") String type

    ) {
        try {
            return (ResponseEntity) balanceSheetService.exportBalanceSheetReport(cid, uid, fiscalYearId, fromPeriod, toPeriod, reportId, file, type);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }


    @PostMapping("/statement-income/export")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "export statement income "
            , description = "export report View statement income "
            , tags = {"TransactionItem"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity exportStatementIncomeReport(@Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
                                                         @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
                                                         @RequestParam(value = "thisFiscalYearId") Long thisFiscalYearId,
                                                         @RequestParam(value = "fromPeriodThisYear") Long fromPeriodThisYear,
                                                         @RequestParam(value = "toPeriodThisYear") Long toPeriodThisYear,
                                                         @RequestParam(value = "prevFiscalYearId", required = false) Long prevFiscalYearId,
                                                         @RequestParam(value = "fromPeriodPrevYear", required = false) Long fromPeriodPrevYear,
                                                         @RequestParam(value = "toPeriodPrevYear", required = false) Long toPeriodPrevYear,
                                                         @RequestParam(value = "reportId") Long reportId,
                                                         @RequestParam(value = "file", required = false) MultipartFile file,
                                                         @RequestParam(value = "type") String type
    ) {
        try {
            return (ResponseEntity) statementIncomeService.exportStatementIncomeReport(cid, uid, reportId,
                    thisFiscalYearId, fromPeriodThisYear, toPeriodThisYear,
                    prevFiscalYearId, fromPeriodPrevYear, toPeriodPrevYear, file, type);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/report-cash-flow-indirect/export")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View report cash flow indirect"
            , description = "View report cash flow indirect"
            , tags = {"Report cash flow indirect"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity exportCashFlowIndirect(@Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
                                                    @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
                                                    @RequestParam(value = "thisFiscalYearId") Long thisFiscalYearId,
                                                    @RequestParam(value = "fromPeriodThisYear") Long fromPeriodThisYear,
                                                    @RequestParam(value = "toPeriodThisYear") Long toPeriodThisYear,
                                                    @RequestParam(value = "prevFiscalYearId", required = false) Long prevFiscalYearId,
                                                    @RequestParam(value = "fromPeriodPrevYear", required = false) Long fromPeriodPrevYear,
                                                    @RequestParam(value = "toPeriodPrevYear", required = false) Long toPeriodPrevYear,
                                                    @RequestParam(value = "reportId") Long reportId,
                                                    @RequestParam(value = "file", required = false) MultipartFile file,
                                                    @RequestParam(value = "type") String type
    ) {
        try {
            return (ResponseEntity) reportCashFlowService.exportCashFlow(cid, uid, reportId,
                    thisFiscalYearId, fromPeriodThisYear, toPeriodThisYear,
                    prevFiscalYearId, fromPeriodPrevYear, toPeriodPrevYear, file, type);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/report-cash-flow-direct/export")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View report cash flow direct"
            , description = "View report cash flow direct"
            , tags = {"Report cash flow indirect"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity exportCashFlowDirect(@Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
                                                  @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
                                                  @RequestParam(value = "thisFiscalYearId") Long thisFiscalYearId,
                                                  @RequestParam(value = "fromPeriodThisYear") Long fromPeriodThisYear,
                                                  @RequestParam(value = "toPeriodThisYear") Long toPeriodThisYear,
                                                  @RequestParam(value = "prevFiscalYearId", required = false) Long prevFiscalYearId,
                                                  @RequestParam(value = "fromPeriodPrevYear", required = false) Long fromPeriodPrevYear,
                                                  @RequestParam(value = "toPeriodPrevYear", required = false) Long toPeriodPrevYear,
                                                  @RequestParam(value = "reportId") Long reportId,
                                                  @RequestParam(value = "file", required = false) MultipartFile file,
                                                  @RequestParam(value = "type") String type
    ) {
        try {
            return (ResponseEntity) reportCashFlowService.exportCashFlow(cid, uid, reportId,
                    thisFiscalYearId, fromPeriodThisYear, toPeriodThisYear,
                    prevFiscalYearId, fromPeriodPrevYear, toPeriodPrevYear, file, type);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("trial-balance/export-data")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_GL - List By Trial Balance Report - Export Data",
            description = "ERP_GL - List By Trial Balance Report - Export Data",
            tags = {"GLReportAPI"}
    )
    @Parameter(
            in = ParameterIn.HEADER,
            description = "Addition Key to bypass authen",
            name = "key",
            schema = @Schema(implementation = String.class)
    )
    ResponseEntity<?> exportDataReportTrialBalance(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @Parameter(description = "Param File") @RequestPart(value = "file", required = false) MultipartFile file,
            @Parameter(description = "Param Json Data") @RequestPart(value = "jsonData") String jsonData) {
        try {
            return glService.exportDataReportTrialBalance(cid, uid, file, jsonData);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("balance-sheet/export-data")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_GL - List By Balance Sheet Report - Export Data",
            description = "ERP_GL - List By Balance Sheet Report - Export Data",
            tags = {"GLReportAPI"}
    )
    @Parameter(
            in = ParameterIn.HEADER,
            description = "Addition Key to bypass authen",
            name = "key",
            schema = @Schema(implementation = String.class)
    )
    ResponseEntity<?> exportDataReportBalanceSheet(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @Parameter(description = "Param File") @RequestPart(value = "file", required = false) MultipartFile file,
            @Parameter(description = "Param Json Data") @RequestPart(value = "jsonData") String jsonData) {
        try {
            return glBalanceSheetService.exportDataReportBalanceSheet(cid, uid, file, jsonData);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("statement-income/export-data")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_GL - List By Statement Income Report - Export Data",
            description = "ERP_GL - List By Statement Income Report - Export Data",
            tags = {"GLReportAPI"}
    )
    @Parameter(
            in = ParameterIn.HEADER,
            description = "Addition Key to bypass authen",
            name = "key",
            schema = @Schema(implementation = String.class)
    )
    ResponseEntity<?> exportDataReportStatementIncome(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @Parameter(description = "Param File") @RequestPart(value = "file", required = false) MultipartFile file,
            @Parameter(description = "Param Json Data") @RequestPart(value = "jsonData") String jsonData) {
        try {
            return glStatementIncomeService.exportDataReportStatementIncome(cid, uid, file, jsonData);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("cash-flow/export-data")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_GL - List By Cash Flow Report - Export Data",
            description = "ERP_GL - List By Cash Flow Report - Export Data",
            tags = {"GLReportAPI"}
    )
    @Parameter(
            in = ParameterIn.HEADER,
            description = "Addition Key to bypass authen",
            name = "key",
            schema = @Schema(implementation = String.class)
    )
    ResponseEntity<?> exportDataReportCashFlow(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @Parameter(description = "Param File") @RequestPart(value = "file", required = false) MultipartFile file,
            @Parameter(description = "Param Json Data") @RequestPart(value = "jsonData") String jsonData) {
        try {
            return glCashFlowService.exportDataReportCashFlow(cid, uid, file, jsonData);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

//    @PostMapping("/report-profit-analysis")
//    @ActionMapping(action = Permission.VIEW)
//    @Operation(summary = "Report"
//            , description = "Report"
//            , tags = {"Report"})
//    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
//            , schema = @Schema(implementation = String.class))
//    public ResponseEntity reportProfitAnalysis(
//            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
//            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
//            , @RequestBody ReportProfitAnalysisReqDTO payload) {
//        try {
//            return ResponseUtils.handlerSuccess(glCashFlowService.reportProfitAnalysis(cid, uid, payload));
//        } catch (Exception ex) {
//            return ResponseUtils.handlerException(ex);
//        }
//    }

    @PostMapping("/report-profit-loss")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Report"
            , description = "Report"
            , tags = {"Report"})
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    public ResponseEntity<?> reportProfitLoss(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody ProfitLossRequest payload) {
        try {
            return ResponseUtils.handlerSuccess(service.generateReport(cid, uid, payload));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

}

package com.xdp.erp.accounting.api;

import com.xdp.erp.accounting.service.BalanceSheetReportService;
import com.xdp.erp.accounting.service.StatementIncomeReportService;
import com.xdp.erp.accounting.service.TrialBalanceService;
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
@RequestMapping("gl-report")
@RequiredArgsConstructor
@Tag(name = "Gl Report", description = "Gl Report API ")
public class ReportApi {

    private final TrialBalanceService service;

    private final BalanceSheetReportService balanceSheetService;

    private final StatementIncomeReportService statementIncomeService;

    @GetMapping("/trial-balance")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View trial balance "
            , description = "View report trial-balance "
            , tags = { "TransactionItem" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getTrialBalance(@Parameter(description = "Id of Company") @RequestHeader Long cid,
                                    @Parameter(description = "Id of User") @RequestHeader String uid,
                                    @RequestParam Long fiscalYearId,
                                    @RequestParam(value = "fromPeriod") Long fromPeriod,
                                    @RequestParam(value = "toPeriod") Long toPeriod,
                                    @RequestParam(value = "sobId") Long sobId
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.reportTrialBalance(cid, uid, fiscalYearId, fromPeriod, toPeriod, sobId));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/balance-sheet")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View balance-sheet "
            , description = "View report balance-sheet "
            , tags = { "TransactionItem" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getBalanceSheetReport(@Parameter(description = "Id of Company") @RequestHeader Long cid,
                                             @Parameter(description = "Id of User") @RequestHeader String uid,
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
            , tags = { "TransactionItem" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getStatementIncomeReport(@Parameter(description = "Id of Company") @RequestHeader Long cid,
                                                      @Parameter(description = "Id of User") @RequestHeader String uid,
                                                      @RequestParam(value = "thisFiscalYearId") Long thisFiscalYearId,
                                                      @RequestParam(value = "fromPeriodThisYear") Long fromPeriodThisYear,
                                                      @RequestParam(value = "toPeriodThisYear") Long toPeriodThisYear,
                                                      @RequestParam(value = "prevFiscalYearId") Long prevFiscalYearId,
                                                      @RequestParam(value = "fromPeriodPrevYear") Long fromPeriodPrevYear,
                                                      @RequestParam(value = "toPeriodPrevYear") Long toPeriodPrevYear,
                                                      @RequestParam(value = "reportId") Long reportId
    ) {
        try {
            return ResponseUtils.handlerSuccess(statementIncomeService.reportStatementIncome(cid, uid,
                    thisFiscalYearId, fromPeriodThisYear, toPeriodThisYear,
                    prevFiscalYearId, fromPeriodPrevYear, toPeriodPrevYear,
                    reportId));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }
}

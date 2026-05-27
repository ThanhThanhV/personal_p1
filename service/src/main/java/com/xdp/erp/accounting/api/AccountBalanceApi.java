package com.xdp.erp.accounting.api;

import com.xdp.erp.accounting.dto.AccountBalanceDTO;
import com.xdp.erp.accounting.dto.CashBookDTO;
import com.xdp.erp.accounting.service.AccountBalanceService;
import com.xdp.erp.accounting.service.export.GLAccountBalanceService;
import com.xdp.erp.accounting.service.export.ReportDetailAccountServiceV2;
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

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

@RestController
@RequestMapping("account-balance")
@RequiredArgsConstructor
@Tag(name = "Account Balance API", description = "AccountBalanceAPI")
public class AccountBalanceApi {

    private final AccountBalanceService service;
    private final GLAccountBalanceService glService;
    private final ReportDetailAccountServiceV2 reportDetailAccountServiceV2;

    @PostMapping()
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Respon data AccountBalance"
            , description = "Respon data AccountBalance"
            , tags = { "AccountBalance" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity AccountBalance(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @Parameter(description = "from Date") @RequestParam String fromDate
            , @Parameter(description = "to Date") @RequestParam String toDate
            , @Parameter(description = "level") @RequestParam Integer level
            , @Parameter(description = "Sob") @RequestParam(required = false) Long sobId
            , @Parameter(description = "search") @RequestParam(required = false, defaultValue = "") String search
    ) {
        try {
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy/MM/dd");
            ZoneId zoneId = ZoneId.of("Asia/Ho_Chi_Minh");
            Instant fromDateInstant = LocalDate.parse(fromDate, formatter)
                    .atStartOfDay(zoneId)
                    .toInstant();

            Instant toDateInstant = LocalDate.parse(toDate, formatter)
                    .atTime(LocalTime.MAX)
                    .atZone(zoneId)
                    .toInstant();
            List<AccountBalanceDTO> results = service.getDataAccountBalance(cid, uid, fromDateInstant,toDateInstant, sobId, search, level);
            return ResponseUtils.handlerSuccess(results);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/cash-book")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Respon data AccountBalance"
            , description = "Respon data AccountBalance"
            , tags = { "AccountBalance" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity CashBook(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @Parameter(description = "from Date") @RequestParam String fromDate
            , @Parameter(description = "to Date") @RequestParam String toDate
            , @Parameter(description = "Sob") @RequestParam(required = false) Long sobId
            , @Parameter(description = "accountIds") @RequestParam(required = false) List<Long> accountIds
            , @Parameter(description = "accountIdOffsetS") @RequestParam(required = false) List<Long> accountIdOffsetS
            , @Parameter(description = "level") @RequestParam(required = false) Integer level
            , @Parameter(description = "search") @RequestParam(required = false, defaultValue = "") String search
            , @Parameter(description = "type") @RequestParam(required = false, defaultValue = "") String type
            , @Parameter(description = "currencyId") @RequestParam(required = false) Long currencyId
            , @Parameter(description = "reportMoneyType") @RequestParam(required = false) Long reportMoneyType
    ) {
        try {
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy/MM/dd");
            ZoneId zoneId = ZoneId.of("Asia/Ho_Chi_Minh");
            Instant fromDateInstant = LocalDate.parse(fromDate, formatter)
                    .atStartOfDay(zoneId)
                    .toInstant();

            Instant toDateInstant = LocalDate.parse(toDate, formatter)
                    .atTime(LocalTime.MAX)
                    .atZone(zoneId)
                    .toInstant();
            List<CashBookDTO> results = service.getDataCashBook(
                    cid, uid, fromDateInstant,toDateInstant, sobId, search, accountIds, accountIdOffsetS, level, type, currencyId, reportMoneyType
            );
            return ResponseUtils.handlerSuccess(results);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("export")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Respon data AccountBalance"
            , description = "Respon data AccountBalance"
            , tags = { "AccountBalance" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity ExportAccountBalance(
              @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @Parameter(description = "from Date") @RequestParam String fromDate
            , @Parameter(description = "to Date") @RequestParam String toDate
            , @Parameter(description = "Sob") @RequestParam(required = false) Long sobId
            , @Parameter(description = "search") @RequestParam(required = false, defaultValue = "") String search
            , @RequestParam(value = "file", required = false) MultipartFile file
            , @RequestParam(value = "type") String type
            , @RequestParam(value = "level") Integer level
    ) {
        try {
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy/MM/dd");
            ZoneId zoneId = ZoneId.of("Asia/Ho_Chi_Minh");
            Instant fromDateInstant = LocalDate.parse(fromDate, formatter)
                    .atStartOfDay(zoneId)
                    .toInstant();

            Instant toDateInstant = LocalDate.parse(toDate, formatter)
                    .atTime(LocalTime.MAX)
                    .atZone(zoneId)
                    .toInstant();
            return (ResponseEntity) service.ExportAccountBalance(cid, uid, fromDateInstant, toDateInstant, sobId, search, file,type, level);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("export-data")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_GL - List By Account Balance Report - Export Data",
            description = "ERP_GL - List By Account Balance Report - Export Data",
            tags = {"AccountBalanceAPI"}
    )
    @Parameter(
            in = ParameterIn.HEADER,
            description = "Addition Key to bypass authen",
            name = "key",
            schema = @Schema(implementation = String.class)
    )
    ResponseEntity<?> exportDataReportAccountBalance(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @Parameter(description = "Param File") @RequestPart(value = "file", required = false) MultipartFile file,
            @Parameter(description = "Param Json Data") @RequestPart(value = "jsonData") String jsonData) {
        try {
            return glService.exportDataReportAccountBalance(cid, uid, file, jsonData);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("detail/export-data")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_GL - List By Account Balance Report - Export Data",
            description = "ERP_GL - List By Account Balance Report - Export Data",
            tags = {"AccountBalanceAPI"}
    )
    @Parameter(
            in = ParameterIn.HEADER,
            description = "Addition Key to bypass authen",
            name = "key",
            schema = @Schema(implementation = String.class)
    )
    ResponseEntity<?> exportDataReportAccountBalanceDetail(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @Parameter(description = "Param File") @RequestPart(value = "file", required = false) MultipartFile file,
            @Parameter(description = "Param Json Data") @RequestPart(value = "jsonData") String jsonData) {
        try {
            return glService.exportDataReportAccountBalanceDetail(cid, uid, file, jsonData);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/details/export-data")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_GL - Report Detail Accounts - Export Data",
            description = "ERP_GL - Report Detail Accounts - Export Data",
            tags = {"GLReportAPI"}
    )
    @Parameter(
            in = ParameterIn.HEADER,
            description = "Addition Key to bypass authen",
            name = "key",
            schema = @Schema(implementation = String.class)
    )
    ResponseEntity<?> exportDataReportDetailAccounts(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @Parameter(description = "Param File") @RequestPart(value = "file", required = false) MultipartFile file,
            @Parameter(description = "Param Json Data") @RequestPart(value = "jsonData") String jsonData) {
        try {
            return reportDetailAccountServiceV2.exportDataReportDetailAccounts(cid, uid, file, jsonData);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

}

package com.xdp.erp.accounting.api;

import com.xdp.erp.accounting.service.AccountCustomerHistoryService;
import com.xdp.erp.accounting.service.ErpMdModuleService;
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

import java.util.Date;

import static com.xdp.erp.accounting.utils.DateTimeUtils.normalizeFromDate;
import static com.xdp.erp.accounting.utils.DateTimeUtils.normalizeToDateExclusive;

@RestController
@RequestMapping("account-customer-history")
@RequiredArgsConstructor
@Tag(name = "AccountCustomerHistoryAPI", description = "Account Customer History API")
public class AccountCustomerHistoryApi {

    private final AccountCustomerHistoryService service;

    private final ARAccountCustomerHistoryService arService;

    @GetMapping("/end-balance-credit-management")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Get End Balance Credit Management by CustomerId"
            , description = "Get End Balance Credit Management by CustomerId"
            , tags = { "AccountCustomerHistory" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getEndBalanceCreditManagement(
            @Parameter(description = "Id of Company") @RequestHeader Long cid
            , @Parameter(description = "Id of User") @RequestHeader String uid
            , @Parameter(description = "CustomerId") @RequestParam Long customerId
    ){
        try {
            return ResponseUtils.handlerSuccess(service.getEndBalanceCreditManagement(cid, uid, customerId));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/list-trial-balance")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "List by Trial Balance Report"
            , description = "List by Trial Balance Report"
            , tags = { "AccountCustomerHistory"  }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity listTrialBalance(
            @Parameter(description = "Id of Company") @RequestHeader Long cid
            , @Parameter(description = "Id of User") @RequestHeader String uid
            , @Parameter(description = "accountIds") @RequestParam String accountIds
            , @RequestParam(value = "customerIds", required = false, defaultValue = "0") String customerIds
            , @RequestParam(value = "fromDate", required = false) Date fromDate
            , @RequestParam(value = "toDate", required = false) Date toDate
    ) {
        try{
            return ResponseUtils.handlerSuccess(service.listTrialBalanceV2(
                    cid, uid, customerIds, accountIds,
                    normalizeFromDate(fromDate), normalizeToDateExclusive(toDate)));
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


//    @PostMapping("list-trial-balance/export")
//    @ActionMapping(action = Permission.VIEW)
//    @Operation(summary = "export data "
//            , description = "export data "
//            , tags = { "GL" }
//    )
//    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
//            , schema = @Schema(implementation = String.class))
//    protected ResponseEntity exportTrialBalance(
//            @Parameter(description = "Id of Company") @RequestHeader Long cid
//            , @Parameter(description = "Id of User") @RequestHeader String uid
//            , @Parameter(description = "accountIds") @RequestParam String accountIds
//            , @RequestParam(value = "customerIds", required = false, defaultValue = "0") String customerIds
//            , @RequestParam(value = "fromDate", required = false) Date fromDate
//            , @RequestParam(value = "toDate", required = false) Date toDate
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
            @Parameter(description = "Id of Company") @RequestHeader Long cid,
            @Parameter(description = "Id of User") @RequestHeader String uid,
            @Parameter(description = "Param File") @RequestPart(value = "file", required = false) MultipartFile file,
            @Parameter(description = "Param Json Data") @RequestPart(value = "jsonData") String jsonData) {
        try {
            return arService.exportDataTrialBalance(cid, uid, file, jsonData);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

}

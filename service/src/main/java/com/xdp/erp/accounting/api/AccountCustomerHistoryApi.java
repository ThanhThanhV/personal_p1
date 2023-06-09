package com.xdp.erp.accounting.api;

import com.xdp.erp.accounting.dto.UpdateAccountHistoryDTO;
import com.xdp.erp.accounting.service.AccountCustomerHistoryService;
import com.xdp.erp.accounting.service.AccountHistoryService;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.erp.md.share.dto.AccountHistoryDTO;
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

import java.util.Date;
import java.util.List;
@RestController
@RequestMapping("account-customer-history")
@RequiredArgsConstructor
@Tag(name = "AccountCustomerHistory", description = "AccountCustomerHistory API ")
public class AccountCustomerHistoryApi {

    private final AccountCustomerHistoryService service;

    private final ErpMdModuleService erpMdModuleService;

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
            , @RequestParam(value = "accountIds", required = false) String accountIds
    ){
        try {
            return ResponseUtils.handlerSuccess(service.getEndBalanceCreditManagement(cid, uid, customerId, accountIds));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/list-trial-balance")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "List by Trial Balance Report"
            , description = "List by Trial Balance Report"
            , tags = { "ArPaymentHeader"  }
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
            ;
            return ResponseUtils.handlerSuccess(service.listTrialBalance(cid, uid, customerIds, accountIds, fromDate, toDate));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }
}

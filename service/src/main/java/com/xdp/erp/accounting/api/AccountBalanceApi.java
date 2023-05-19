package com.xdp.erp.accounting.api;
import com.xdp.erp.accounting.dto.AccountBalanceDTO;
import com.xdp.erp.accounting.dto.AccountBalanceDetailDTO;
import com.xdp.erp.accounting.service.AccountBalanceService;
import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.policy.utils.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Date;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("account-balance")
@RequiredArgsConstructor
@Tag(name = "AccountBalance", description = "AccountBalance API ")
public class AccountBalanceApi {
    private final AccountBalanceService service;

    @PostMapping()
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Respon data AccountBalance"
            , description = "Respon data AccountBalance"
            , tags = { "AccountBalance" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity AccountBalance(
            @Parameter(description = "Id of Company") @RequestHeader Long cid
            , @Parameter(description = "Id of User") @RequestHeader String uid
            , @Parameter(description = "from Date") @RequestParam Date fromDate
            , @Parameter(description = "to Date") @RequestParam Date toDate
            , @Parameter(description = "Sob") @RequestParam(required = false) Long sobId
            , @RequestBody AccountBalanceDetailDTO request) {
        try {
            List<AccountBalanceDTO> results = service.getDataAccountBalance(cid, uid, fromDate,toDate, sobId, request);
            return ResponseUtils.handlerSuccess(results);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

}

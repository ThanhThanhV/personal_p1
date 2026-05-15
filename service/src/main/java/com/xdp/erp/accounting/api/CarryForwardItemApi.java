package com.xdp.erp.accounting.api;

import com.xdp.erp.accounting.service.CarryForwardItemService;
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

import java.time.Instant;
import java.util.Map;

@RestController
@RequestMapping("carry-forward-item")
@RequiredArgsConstructor
@Tag(name = "Carry Forward Item", description = "Carry Forward Item API ")
public class CarryForwardItemApi {
    private final CarryForwardItemService service;

    @GetMapping("/item/account")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View CarryForwardItem"
            , description = "View single CarryForwardItem"
            , tags = { "CarryForwardItem"  }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity search(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @Parameter(description = "accountId") Long accountId) {
        try{
            return ResponseUtils.handlerSuccess(service.getItemByAccountId(cid, accountId));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }
}

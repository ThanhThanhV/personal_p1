package com.xdp.erp.accounting.api;

import com.xdp.erp.accounting.service.ArPaymentDetailsService;
import com.xdp.erp.accounting.service.ArPaymentDetailsService;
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
@RequestMapping("ar-payment-details")
@RequiredArgsConstructor
@Tag(name = "Ar Payment Details", description = "Ar Payment Details ")
public class ArPaymentDetailsApi {
    private final ArPaymentDetailsService service;

    @GetMapping("/list-by-header/{headerId}")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View Ar Payment Details by headerId "
            , description = "View Ar Payment Details by headerId, path param is PaymentactionId"
            , tags = { "ArPaymentDetails" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getById(
            @Parameter(description = "Id of Company") @RequestHeader Long cid
            , @Parameter(description = "Id of User") @RequestHeader String uid
            , @Parameter(description = "Path Variable") @PathVariable(value = "headerId") Long headerId){
        try {
            return ResponseUtils.handlerSuccess(service.listByArPaymentHeaderId(cid, headerId));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

}

package com.xdp.erp.accounting.api;

import com.xdp.erp.accounting.service.ConvertCurrencyToTextService;
import com.xdp.erp.accounting.service.CountService;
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
@RequestMapping("count")
@RequiredArgsConstructor
@Tag(name = "Count", description = "Count API ")
public class CountApi {

    private final CountService service;

    private final ConvertCurrencyToTextService convertCurrencyToTextService;

    @GetMapping("/sale-person")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Count Sale Person in Transaction"
            , description = "Count Sale Person in Transaction"
            , tags = { "Count" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getById(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestParam(value = "salePersonIds", defaultValue = "0") String salePersonIds){
        try {
            return ResponseUtils.handlerSuccess(service.countSalePerson(cid, salePersonIds));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/exchange-rate")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Count ExchangeRate in Transaction"
            , description = "Count ExchangeRate in Transaction"
            , tags = { "Count" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity countExchangeRate(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestParam(value = "exchangeRateIds", defaultValue = "0") String exchangeRateIds){
        try {
            return ResponseUtils.handlerSuccess(service.countExchangeRate(cid, exchangeRateIds));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/import-currency")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Count ExchangeRate in Transaction"
            , description = "Count ExchangeRate in Transaction"
            , tags = { "Count" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity currency(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
    ){
        try {
            return ResponseUtils.handlerSuccess(service.currency(cid, uid));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/convert-money-to-word")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Convert Money to Word"
            , description = "Convert Money to Word"
            , tags = { "Count" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity convertMoneyToString(
            @RequestParam(value = "money", defaultValue = "0") String money,
            @RequestParam(value = "currencyCode", defaultValue = "đồng") String currencyCode
    ){
        try {
            return ResponseUtils.handlerSuccess(convertCurrencyToTextService.convertMoneyToString(money, currencyCode));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }
}

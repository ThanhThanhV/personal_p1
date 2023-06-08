//package com.xdp.erp.accounting.api;
//
//import com.xdp.erp.accounting.dto.UpdateAccountHistoryDTO;
//import com.xdp.erp.accounting.request.CreateApTransHeaderDTO;
//import com.xdp.erp.accounting.service.AccountHistoryBackdateService;
//import com.xdp.erp.accounting.service.AccountHistoryService;
//import com.xdp.erp.accounting.service.ErpMdModuleService;
//import com.xdp.erp.md.share.dto.AccountHistoryBackdateDTO;
//import com.xdp.erp.md.share.dto.AccountHistoryDTO;
//import com.xdp.lib.annotation.ActionMapping;
//import com.xdp.lib.utils.ResponseUtils;
//import com.xdp.policy.utils.Permission;
//import io.swagger.v3.oas.annotations.Operation;
//import io.swagger.v3.oas.annotations.Parameter;
//import io.swagger.v3.oas.annotations.enums.ParameterIn;
//import io.swagger.v3.oas.annotations.media.Schema;
//import io.swagger.v3.oas.annotations.tags.Tag;
//import lombok.RequiredArgsConstructor;
//import org.springframework.http.ResponseEntity;
//import org.springframework.web.bind.annotation.*;
//
//import java.util.List;
//
//@RestController
//@RequestMapping("account-history-backdate")
//@RequiredArgsConstructor
//@Tag(name = "AccountHistoryBackdate", description = "AccountHistoryBackdate API ")
//public class AccountHistoryBackdateApi {
//
//    private final AccountHistoryBackdateService service;
//
//    @GetMapping("{id}")
//    @ActionMapping(action = Permission.VIEW)
//    @Operation(summary = "View AccountHistoryBackdate by Id "
//            , description = "View single AccountHistoryBackdate, path param is AccountHistoryBackdateId"
//            , tags = { "AccountHistoryBackdate" }
//    )
//    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
//            , schema = @Schema(implementation = String.class))
//    protected ResponseEntity getById(
//            @Parameter(description = "Id of Company") @RequestHeader Long cid
//            , @Parameter(description = "Id of User") @RequestHeader String uid
//            , @Parameter(description = "Path Variable") @PathVariable(value = "id") Long id){
//        try {
//            return ResponseUtils.handlerSuccess(service.findByCompanyIdAndId(cid, id));
//        } catch (Exception ex) {
//            return ResponseUtils.handlerException(ex);
//        }
//    }
//
//    @PostMapping("")
//    @ActionMapping(action = Permission.CREATE)
//    @Operation(summary = "Create AccountHistoryBackdate "
//            , description = "Create AccountHistoryBackdate"
//            , tags = { "AccountHistoryBackdate" }
//    )
//    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
//            , schema = @Schema(implementation = String.class))
//    protected ResponseEntity create(
//            @Parameter(description = "Id of Company") @RequestHeader Long cid
//            , @Parameter(description = "Id of User") @RequestHeader String uid
//            , @RequestBody AccountHistoryBackdateDTO request) {
//        try {
//            return ResponseUtils.handlerSuccess(service.create(cid, uid, request));
//        } catch (Exception ex) {
//            return ResponseUtils.handlerException(ex);
//        }
//    }
//
//}

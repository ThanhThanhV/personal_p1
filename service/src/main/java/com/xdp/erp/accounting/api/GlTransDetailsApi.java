package com.xdp.erp.accounting.api;

import com.xdp.erp.accounting.request.CoCostdeprReq;
import com.xdp.erp.accounting.service.GlTransDetailsService;
import com.xdp.erp.accounting.share.dto.GlTransDetailsDTO;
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
@RequestMapping("gl-trans-details")
@RequiredArgsConstructor
@Tag(name = "Gl Trans Detail", description = "Gl Trans Detail API ")
public class GlTransDetailsApi {
    private final GlTransDetailsService service;

    @PutMapping("/{id}")
    @ActionMapping(action = Permission.UPDATE)
    @Operation(summary = "Update Gl Trans Detail by Id "
            , description = "Update single Transaction, path param is TransactionId"
            , tags = { "TransactionItem" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity update(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @Parameter(description = "Path Variable") @PathVariable(value = "id") Long id
            , @RequestBody GlTransDetailsDTO dto) {
        try {
            return ResponseUtils.handlerSuccess(service.update(cid, uid, id, dto));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @DeleteMapping("{id}")
    @ActionMapping(action = Permission.DELETE)
    @Operation(summary = "Delete Transaction by Id "
            , description = "Delete single Transaction, path param is TransactionId"
            , tags = { "TransactionItem" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity deleteById(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @Parameter(description = "Path Variable") @PathVariable(value = "id") Long id){
        try {
            return ResponseUtils.handlerSuccess(service.markDelete(cid, uid, id));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("{id}")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View Gl Trans Detail by Id "
            , description = "View single Gl Trans Detail, path param is TransactionItemId"
            , tags = { "TransactionItem" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getById(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @Parameter(description = "Path Variable") @PathVariable(value = "id") Long id){
        try {
            return ResponseUtils.handlerSuccess(service.findByCompanyIdAndId(cid, id));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/list/{glTransHeaderId}")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View List Gl Trans Detail by Id "
            , description = "View list Gl Trans Detail, path param is Gl Trans Detail"
            , tags = { "TransactionItem" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity listByGlTransHeaderId(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @Parameter(description = "Path Variable") @PathVariable(value = "glTransHeaderId") Long glTransHeaderId){
        try {
            return ResponseUtils.handlerSuccess(service.listByGlTransHeaderId(cid, glTransHeaderId));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/get-all")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View All Transaction "
            , description = "View All Gl Trans Detail"
            , tags = { "TransactionItem" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getAll(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestParam( value = "status", defaultValue = "-1") Integer status
            ){
        try {
            return ResponseUtils.handlerSuccess(service.getAll(cid, status));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/count-by-accountId")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Count Gl Trans Detail by accountId "
            , description = "Count Gl Trans Detail by accountId, path param is accountId"
            , tags = { "TransactionItem" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity countByAccountId(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestParam(value = "accountId") Long accountId){
        try {
            return ResponseUtils.handlerSuccess(service.countByAccountId(cid, accountId));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

//    @PostMapping("/export/{glTransHeaderId}")
//    @ActionMapping(action = Permission.VIEW)
//    @Operation(summary = "View List Gl Trans Detail by Id "
//            , description = "View list Gl Trans Detail, path param is Gl Trans Detail"
//            , tags = { "TransactionItem" }
//    )
//    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
//            , schema = @Schema(implementation = String.class))
//    protected ResponseEntity exportListByGlTransHeaderId(
//            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
//            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
//            , @Parameter(description = "Path Variable") @PathVariable(value = "glTransHeaderId") Long glTransHeaderId
//            , @RequestParam(value = "file", required = false) MultipartFile file,
//              @RequestParam(value = "type") String type
//            ){
//        try {
//            return (ResponseEntity)service.exportListByGlTransHeaderId(cid,uid,glTransHeaderId,file,type);
//        } catch (Exception ex) {
//            return ResponseUtils.handlerException(ex);
//        }
//    }

    @PostMapping("/co-cost-depr")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Count Gl Trans Detail by CoCostdeprReq "
            , description = "Count Gl Trans Detail by accountId, path param is CoCostdeprReq"
            , tags = { "TransactionItem" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity coCostDepr(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody CoCostdeprReq request){
        try {
            return ResponseUtils.handlerSuccess(service.coCostDepr(cid, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/update-id")
    protected ResponseEntity updateId(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid){
        try {
            return ResponseUtils.handlerSuccess(service.updateId(cid));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/convert-item-id")
    protected ResponseEntity convertItemId(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid){
        try {
            return ResponseUtils.handlerSuccess(service.convertItemId(cid));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }
}

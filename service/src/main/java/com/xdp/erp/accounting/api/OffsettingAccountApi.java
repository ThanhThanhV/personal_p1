package com.xdp.erp.accounting.api;

import com.xdp.erp.accounting.request.OffsettingDocumentRequest;
import com.xdp.erp.accounting.service.OffsettingAccountService;
import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.policy.utils.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Date;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("offsetting-account")
@RequiredArgsConstructor
@Tag(name = "Offsetting Account Determination", description = "Offsetting Account Determination")
public class OffsettingAccountApi {

    private final OffsettingAccountService service;

    @GetMapping("/view-document-offsetting")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View Document Offsetting"
            , description = "View Document Offsetting"
            , tags = { "View Document Offsetting" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getDocumentOffsetting(@Parameter(description = "Id of Company") @RequestHeader Long cid,
                                             @Parameter(description = "Id of User") @RequestHeader String uid,
                                             @RequestParam(value = "searchKey", defaultValue = "#") String key,
                                             @RequestParam(value = "fromDate", required = false) Date fromDate,
                                             @RequestParam(value = "toDate", required = false) Date toDate,
                                             @RequestParam(value = "documentNumber", required = false) String documentNumber,
                                             @RequestParam(value = "documentTypeId", defaultValue = "0", required = false) String documentTypeId,
                                             @RequestParam(value = "offsetStatus", required = false) Integer offsetStatus,
                                             @RequestParam(value = "createdBy", required = false) String createdBy,
                                             Pageable pageable
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.getDocumentOffsetting(cid, uid, key, fromDate, toDate,
                    documentNumber, documentTypeId, offsetStatus, createdBy, pageable));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/view-document-detail")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View Document Detail"
            , description = "View Document Detail"
            , tags = { "View Document Detail" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getDocumentOffsettingDetail(@Parameter(description = "Id of Company") @RequestHeader Long cid,
                                                         @Parameter(description = "Id of User") @RequestHeader String uid,
                                                         @RequestParam(value = "transHeaderId") Long transHeaderId) {
        try {
            return ResponseUtils.handlerSuccess(service.getDocumentOffsettingDetail(cid, uid, transHeaderId));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/offsetting-document")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Document Offsetting"
            , description = "Document Offsetting"
            , tags = { "Document Offsetting" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity offsettingDocument(@Parameter(description = "Id of Company") @RequestHeader Long cid,
                                                @Parameter(description = "Id of User") @RequestHeader String uid,
                                                @RequestBody OffsettingDocumentRequest offsettingRequest) {
        try {
            return ResponseUtils.handlerSuccess(service.offsettingDocument(cid, uid, offsettingRequest));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PutMapping("/updateOffsetStatus/{transHeaderId}")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Delete Document Offsetting"
            , description = "Delete Document Offsetting"
            , tags = { "Document Offsetting" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity updateOffsetStatus(@Parameter(description = "Id of Company") @RequestHeader Long cid,
                                                @Parameter(description = "Id of User") @RequestHeader String uid,
                                                @PathVariable(value = "transHeaderId") Long transHeaderId) {
        try {
            service.updateOffsetStatus(cid, uid, transHeaderId);
            return ResponseUtils.handlerSuccess();
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/auto-offsetting-document")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Automation Document Offsetting"
            , description = "Automation Document Offsetting"
            , tags = { "Document Offsetting" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity autoOffsettingDocument(@Parameter(description = "Id of Company") @RequestHeader Long cid,
                                                @Parameter(description = "Id of User") @RequestHeader String uid,
                                                @RequestBody List<Long> transHeaderIds) {
        try {
            return ResponseUtils.handlerSuccess(service.autoOffsettingDocument(cid, uid, transHeaderIds));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/view-document-offsetting/export")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View Document Offsetting"
            , description = "View Document Offsetting"
            , tags = { "View Document Offsetting" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity exportDocumentOffsetting(@Parameter(description = "Id of Company") @RequestHeader Long cid
                                                    ,  @Parameter(description = "Id of User") @RequestHeader String uid
                                                    , @RequestParam(value = "attachment") String attachment
                                                    , @RequestParam(value = "file", required = false) MultipartFile file
                                                    , @RequestParam(value = "type") String type
    ) {
        try {
            return (ResponseEntity)service.exportDocumentOffsetting(cid, uid,attachment,file,type);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

}

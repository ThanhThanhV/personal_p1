package com.xdp.erp.accounting.api;

import com.xdp.erp.accounting.dto.ApTransDetailDTO;
import com.xdp.erp.accounting.model.ApTransDetails;
import com.xdp.erp.accounting.model.ApTransHeader;
import com.xdp.erp.accounting.request.ApTransDetailsReq;
import com.xdp.erp.accounting.request.ApTransHeaderReq;
import com.xdp.erp.accounting.service.ImportTransactionAPService;
import com.xdp.erp.accounting.service.ImportTransactionARService;
import com.xdp.erp.accounting.service.ImportTransactionGLService;
import com.xdp.md.sdk.dto.erp.CompanyCodeDTO;
import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.policy.utils.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;

@RestController
@RequestMapping("import-transaction")
@RequiredArgsConstructor
public class ImportTransactionApi {

    private final ImportTransactionGLService importTransactionGLService;

    private final ImportTransactionARService importTransactionARService;

    private final ImportTransactionAPService importTransactionAPService;

    @PostMapping(value = "/import-trans-gl"
            , consumes = {MediaType.APPLICATION_JSON_VALUE,
            MediaType.MULTIPART_FORM_DATA_VALUE, MediaType.APPLICATION_OCTET_STREAM_VALUE},
            produces = {"application/json"})
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Import transaction from excel",
            description = "Import transaction from excel")
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    public ResponseEntity importTransactionGL(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @RequestPart(value = "file") MultipartFile file) throws IOException, ExecutionException, InterruptedException {
        importTransactionGLService.handleImportGlTrans(cid, uid, file);
        return ResponseUtils.handlerSuccess();
    }

    @PostMapping(value = "/import-trans-ar"
            , consumes = {MediaType.APPLICATION_JSON_VALUE,
            MediaType.MULTIPART_FORM_DATA_VALUE, MediaType.APPLICATION_OCTET_STREAM_VALUE},
            produces = {"application/json"})
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Import transaction from excel",
            description = "Import transaction from excel")
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    public ResponseEntity importTransactionAR(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @RequestPart(value = "file") MultipartFile file) throws IOException {
        importTransactionARService.handleImportARTrans(cid, uid, file);
        return ResponseUtils.handlerSuccess();
    }


    @PostMapping(value = "/import-trans-ap"
            , consumes = {MediaType.APPLICATION_JSON_VALUE,
            MediaType.MULTIPART_FORM_DATA_VALUE, MediaType.APPLICATION_OCTET_STREAM_VALUE},
            produces = {"application/json"})
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Import transaction from excel",
            description = "Import transaction from excel")
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    public ResponseEntity importTransactionAP(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @RequestPart(value = "file") MultipartFile file) throws IOException {
        importTransactionAPService.handleImportAPTrans(cid, uid, file);
        return ResponseUtils.handlerSuccess();
    }

    @GetMapping(value = "/get-template-gl")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Import transaction from excel",
            description = "Import transaction from excel")
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    public ResponseEntity<ByteArrayResource> getTemplateGL(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid) throws IOException {
        return importTransactionGLService.getTemplateGL(cid, uid);
    }

    @GetMapping(value = "/get-template-ar")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Import transaction from excel",
            description = "Import transaction from excel")
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    public ResponseEntity<ByteArrayResource> getTemplateAR(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid) throws IOException {
        return importTransactionARService.getTemplateAR(cid, uid);
    }

    @GetMapping(value = "/get-template-ap")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Import transaction from excel",
            description = "Import transaction from excel")
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    public ResponseEntity<ByteArrayResource> getTemplateAP(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid) throws IOException {
        return importTransactionAPService.getTemplateAP(cid, uid);
    }

}

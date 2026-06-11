package com.xdp.erp.accounting.api;

import com.xdp.erp.accounting.dto.AssetAccountingDTO;
import com.xdp.erp.accounting.model.AssetAccounting;
import com.xdp.erp.accounting.request.AssetAccountingReq;
import com.xdp.erp.accounting.request.ToolAllocationReportRequest;
import com.xdp.erp.accounting.service.AssetAccountingService;
import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.policy.utils.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;


@RestController
@RequestMapping("asset-accounting")
@RequiredArgsConstructor
@Tag(name = "AssetAccounting", description = "AssetAccounting API ")
public class AssetAccountingApi {
    private final AssetAccountingService service;

    @GetMapping("/asset/{id}/{periodId}")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "info data AssetAccounting"
            , description = "info data AssetAccounting"
            , tags = { "AssetAccounting" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getAssetByIdAndPeriod(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @Parameter(description = "Path Variable") @PathVariable(value = "id") Long assetId
            , @Parameter(description = "Path Variable") @PathVariable(value = "periodId") Long periodId
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.getAssetByIdAndPeriod(cid, uid, assetId, periodId));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/asset/{id}")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "info data AssetAccounting"
            , description = "info data AssetAccounting"
            , tags = { "AssetAccounting" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getAsset(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @Parameter(description = "Path Variable") @PathVariable(value = "id") Long assetId
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.getAsset(cid, uid, assetId));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/asset")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "info data AssetAccounting"
            , description = "info data AssetAccounting"
            , tags = { "AssetAccounting" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getAssetByStatus(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestParam(value = "assetStatus", required = false) String assetStatus
            , @RequestParam(value = "assetType", required = false) Integer assetType
            , @RequestParam(value = "sobId", required = false) Long sobId
            , @RequestParam(value = "depSituation", required = false) Boolean depSituation
            , @RequestParam(value = "toStartDeprDate", required = false) String toStartDeprDate
            , @RequestParam(value = "periodId", required = false) Long periodId
    ) {
        try {
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy/MM/dd");
            Instant toStartDeprDateInstant = null;
            if (toStartDeprDate != null && !toStartDeprDate.isBlank()) {
                toStartDeprDateInstant = LocalDate.parse(toStartDeprDate, formatter)
                        .atStartOfDay(ZoneId.of("Asia/Ho_Chi_Minh"))
                        .toInstant();
            }
            
            return ResponseUtils.handlerSuccess(service.getAssetByStatus(cid, uid, assetStatus, assetType, sobId, depSituation, toStartDeprDateInstant , periodId));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/report-asset-depr")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "report data Asset depr"
            , description = "report data Asset depr"
            , tags = { "AssetAccounting" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getReportDepr(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestParam(value = "sobId", required = false) Long sobId
            , @RequestParam(value = "periodIds", required = false) List<Long> periodIds
            , @RequestParam(value = "assetType") Integer assetType
            , @RequestParam(value = "assetStatus", required = false) List<Integer> assetStatus
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.getReportDepr(cid, uid, sobId, periodIds, assetType, assetStatus));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }


    @PostMapping(value = "/import"
            , consumes = {MediaType.APPLICATION_JSON_VALUE,
            MediaType.MULTIPART_FORM_DATA_VALUE, MediaType.APPLICATION_OCTET_STREAM_VALUE},
            produces = {"application/json"})
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Import AssetAccounting from excel",
            description = "Import AssetAccounting from excel")
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    public ResponseEntity importTransactionAP2(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @RequestPart(value = "file") MultipartFile file) throws IOException {
        try {
            Class<AssetAccounting> model = AssetAccounting.class;
            Class<AssetAccountingReq> dtoClass = AssetAccountingReq.class;
            Map<Object, Object> objectMap = new HashMap<>();
            objectMap.put(model, dtoClass);
            List<AssetAccountingDTO> assetAccountingDTOList= service.importAssetAccounting(cid, uid, file, objectMap);
            return ResponseUtils.handlerSuccess(assetAccountingDTOList);
        } catch (Exception exception) {
            return ResponseUtils.handlerException(exception);
        }
    }

    @PostMapping(value = "/report-allocation")
    @ActionMapping(action = Permission.VIEW)
    public ResponseEntity toolAllocationReport(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @RequestBody ToolAllocationReportRequest request) {
        try {
            return ResponseUtils.handlerSuccess(service.toolAllocationReport(cid, uid, request));
        } catch (Exception exception) {
            return ResponseUtils.handlerException(exception);
        }
    }

    @PostMapping(value = "/report-allocation/print")
    @ActionMapping(action = Permission.VIEW)
    public ResponseEntity printAllocationSheet(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @RequestPart(value = "request") String request,
            @RequestPart(value = "file", required = false) MultipartFile file) {
        try {
            return service.export(cid, uid, request, file, "pdf");
        } catch (Exception exception) {
            return ResponseUtils.handlerException(exception);
        }
    }

    @PostMapping(value = "/report-allocation/export-data")
    @ActionMapping(action = Permission.VIEW)
    public ResponseEntity exportAllocationSheet(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @RequestPart(value = "request") String request,
            @RequestPart(value = "file", required = false) MultipartFile file) {
        try {
            return service.export(cid, uid, request, file, "excel");
        } catch (Exception exception) {
            return ResponseUtils.handlerException(exception);
        }
    }

    @PostMapping(value = "/report-depr/print")
    @ActionMapping(action = Permission.VIEW)
    public ResponseEntity printDeprStatic(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @RequestPart(value = "request") String request,
            @RequestPart(value = "file", required = false) MultipartFile file) {
        try {
            return service.export(cid, uid, request, file, "pdf");
        } catch (Exception exception) {
            return ResponseUtils.handlerException(exception);
        }
    }

    @PostMapping(value = "/report-depr/export-data")
    @ActionMapping(action = Permission.VIEW)
    public ResponseEntity exportDeprStatic(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @RequestPart(value = "request") String request,
            @RequestPart(value = "file", required = false) MultipartFile file) {
        try {
            return service.export(cid, uid, request, file, "excel");
        } catch (Exception exception) {
            return ResponseUtils.handlerException(exception);
        }
    }

    @GetMapping(value = "/get-all")
    @ActionMapping(action = Permission.VIEW)
    public ResponseEntity getAll(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid) {
        try {
            return ResponseUtils.handlerSuccess(service.getByStatus(cid, uid));
        } catch (Exception exception) {
            return ResponseUtils.handlerException(exception);
        }
    }
}

package com.xdp.erp.accounting.api;

import com.xdp.erp.accounting.dto.CreateFaTransHeaderDTO;
import com.xdp.erp.accounting.dto.FaTransHeaderDTO;
import com.xdp.erp.accounting.model.FaTransDetails;
import com.xdp.erp.accounting.model.FaTransHeader;
import com.xdp.erp.accounting.request.*;
import com.xdp.erp.accounting.request.oldMd.ApproveRequest;
import com.xdp.erp.accounting.service.FaTransHeaderService;
import com.xdp.erp.accounting.share.dto.DeleteDTO;
import com.xdp.erp.accounting.utils.DateTimeUtils;
import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.policy.utils.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.xdp.erp.accounting.utils.SqlUtil.processSearchString;

@RestController
@RequestMapping("fa-trans-header")
@RequiredArgsConstructor
@Tag(name = "Fa Trans Header", description = "Fa Trans Header ")

public class FaTransHeaderApi {

    private final FaTransHeaderService service;

    @GetMapping("/search")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Search all Transaction with type"
            , description = "Search all Transaction "
            , tags = {"FaTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity search(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid

            , @RequestParam(value = "search", defaultValue = "#") String search
            , @RequestParam(value = "transactionTypeIds", defaultValue = "0") String transactionTypeIds
            , @RequestParam(value = "transactionStages", defaultValue = "0") String transactionStages
            , @RequestParam(value = "fromDocDate", required = false) String fromDocDate
            , @RequestParam(value = "toDocDate", required = false) String toDocDate
            , @RequestParam(value = "fromPostingDate", required = false) String fromPostingDate
            , @RequestParam(value = "toPostingDate", required = false) String toPostingDate
            , @RequestParam(value = "statusWork", defaultValue = "-1") Integer statusWork
            , @RequestParam(value = "fromAmount", required = false) BigDecimal fromAmount
            , @RequestParam(value = "toAmount", required = false) BigDecimal toAmount
            , Pageable pageable) {
        try {
            Instant fromDocDateInstant = DateTimeUtils.convertStringToInstant(fromDocDate);
            Instant toDocDateInstant = DateTimeUtils.convertStringToInstant(toDocDate);
            Instant fromPostingDateInstant = DateTimeUtils.convertStringToInstant(fromPostingDate);
            Instant toPostingDateInstant = DateTimeUtils.convertStringToInstant(toPostingDate);

            Page<Map<String, Object>> results = service.search(cid, uid, processSearchString(search), transactionTypeIds, transactionStages, fromDocDateInstant, toDocDateInstant, fromPostingDateInstant, toPostingDateInstant, statusWork, fromAmount, toAmount, pageable);
            return ResponseUtils.handlerSuccess(results);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/cancel")
    @ActionMapping(action = Permission.CANCEL)
    @Operation(summary = "Cancel FaTransHeader by Id"
            , description = "Cancel FaTransHeader by Id"
            , tags = {"FaTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity cancel(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestParam(value = "id") Long id
            , @RequestParam(value = "postingTypeId") Integer postingTypeId
            , @RequestParam(value = "stageId") Integer stageId
            , @RequestParam(value = "invoiceFormatId", defaultValue = "0") Long invoiceFormatId) {
        try {
            return ResponseUtils.handlerSuccess(service.cancel(cid, uid, id , postingTypeId , stageId , false , null , null));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/cancelable-documents")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "List cancelable FaTransHeader"
            , description = "Danh sách chứng từ FA có thể huỷ hàng loạt (cùng điều kiện với cancel-multi), lọc theo ngày hạch toán"
            , tags = {"FaTransHeader"}
    )
    protected ResponseEntity listCancelableDocuments(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestParam(value = "startDate", required = false) String startDate
            , @RequestParam(value = "endDate", required = false) String endDate
            , Pageable pageable) {
        try {
            Instant fromDateInstant = DateTimeUtils.convertStringToInstant(startDate);
            Instant toDateInstant = DateTimeUtils.convertStringToInstant(endDate);
            return ResponseUtils.handlerSuccess(service.listCancelableDocuments(
                    cid, DateTimeUtils.normalizeFromDate(fromDateInstant),
                    DateTimeUtils.normalizeToDateExclusive(toDateInstant), pageable));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/cancel-multi")
    @ActionMapping(action = Permission.CANCEL)
    @Operation(summary = "Cancel multi FaTransHeader"
            , description = "Tạo chứng từ huỷ nháp (ghi đảo/ghi âm) cho nhiều chứng từ FA, bỏ qua chứng từ lỗi và trả về danh sách thành công/thất bại"
            , tags = {"FaTransHeader"}
    )
    protected ResponseEntity cancelMulti(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody CancelMultiTransHeaderRequest request) {
        try {
            return ResponseUtils.handlerSuccess(service.cancelMulti(cid, uid, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/check-cancel")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "check cancel"
            , description = "check cancel"
            , tags = {"FaTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity checkCancel(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestParam(value = "id") Long id) {
        try {
            return ResponseUtils.handlerSuccess(service.checkCancel(cid, id));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/list")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "List all Transaction with type"
            , description = "List all Transaction "
            , tags = {"FaTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity list(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid) {
        try {
            List<Map<String, Object>> results = service.list(cid, uid);
            return ResponseUtils.handlerSuccess(results);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Create FaTransHeader with mutil Items"
            , description = "Create FaTransHeader with mutil Items"
            , tags = {"FaTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity create(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody CreateFaTransHeader request) {
        try {
            return ResponseUtils.handlerSuccess(service.create(cid, uid, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/validate-import")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Create multi TransactionHeader"
            , description = "Create multi TransactionHeader"
            , tags = {"GlTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity validateImport(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody List<CreateFaTransHeader> dto) {
        try {
            return ResponseUtils.handlerSuccess(service.validateImport(cid, uid, dto));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/import-fa")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Create multi TransactionHeader"
            , description = "Create multi TransactionHeader"
            , tags = {"GlTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity importGl(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody List<CreateFaTransHeader> dto) {
        try {
            return ResponseUtils.handlerSuccess(service.importFa(cid, uid, dto));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }


    @PostMapping("/create-multi")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Create multi FaTransHeader"
            , description = "Create multi FaTransHeader"
            , tags = {"FaTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity createMulti(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody List<CreateFaTransHeader> dto) {
        try {
            return ResponseUtils.handlerSuccess(service.createMulti(cid, uid, dto));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/change-stage")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Change Stage FaTransHeader "
            , description = "Change Stage FaTransHeader"
            , tags = {"FaTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity approve(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody ApproveRequest request) {
        try {
            return ResponseUtils.handlerSuccess(service.changeStage(cid, uid, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/mass-change-stage")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Change Stage FaTransHeader "
            , description = "Change Stage FaTransHeader"
            , tags = {"FaTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity massChangeStage(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody List<ApproveRequest> request) {
        try {
            return ResponseUtils.handlerSuccess(service.massChangeStage(cid, uid, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PutMapping("/{id}")
    @ActionMapping(action = Permission.UPDATE)
    @Operation(summary = "Update FaTransHeader by Id "
            , description = "Update single Transaction, path param is TransactionId"
            , tags = {"FaTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity update(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @Parameter(description = "Path Variable") @PathVariable(value = "id") Long id
            , @RequestBody CreateFaTransHeader dto) {
        try {
            return ResponseUtils.handlerSuccess(service.update(cid, uid, id, dto));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("{id}")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View Transaction by Id "
            , description = "View single Transaction, path param is TransactionId"
            , tags = {"FaTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getById(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @Parameter(description = "Path Variable") @PathVariable(value = "id") Long id) {
        try {
            return ResponseUtils.handlerSuccess(service.findByCompanyIdAndId(cid, id));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @DeleteMapping("{id}")
    @ActionMapping(action = Permission.DELETE)
    @Operation(summary = "Delete Transaction by Id "
            , description = "Delete single Transaction, path param is TransactionId"
            , tags = {"FaTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity deleteById(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @Parameter(description = "Path Variable") @PathVariable(value = "id") Long id) {
        try {
            return ResponseUtils.handlerSuccess(service.markDelete(cid, uid, id));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @DeleteMapping("/delete-multi")
    @ActionMapping(action = Permission.DELETE)
    @Operation(summary = "Delete Transaction by Id "
            , description = "Delete single Transaction, path param is TransactionId"
            , tags = {"FaTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity deleteById(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody DeleteDTO dto) {
        try {
            return ResponseUtils.handlerSuccess(service.deleteMulti(cid, uid, dto));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/get-asset-approved")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "get-asset-approved"
            , description = "get-asset-approved"
            , tags = {"FaTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getAssetApprove(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid

            , @RequestParam(value = "assetId") Long assetId
            , @RequestParam(value = "funcType") Integer funcType
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.getApprovedAsset(cid, uid, assetId, funcType));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/search/all")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Search all FaTrans "
            , description = "Search all FaTrans "
            , tags = {"FaTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity searchAllDocument(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid

            , @RequestParam(value = "search", defaultValue = "#") String search
            , @RequestParam(value = "transactionTypeIds", defaultValue = "0") String transactionTypeIds
            , @RequestParam(value = "transactionStages", defaultValue = "0") String transactionStages
            , @RequestParam(value = "fromDocDate", required = false) String fromDocDate
            , @RequestParam(value = "toDocDate", required = false) String toDocDate
            , @RequestParam(value = "fromPostingDate", required = false) String fromPostingDate
            , @RequestParam(value = "toPostingDate", required = false) String toPostingDate
            , @RequestParam(value = "assetTypes", required = false, defaultValue = "0") String assetTypes
            , @RequestParam(value = "assetId", required = false) Long assetId
            , @RequestParam(value = "statusWork", defaultValue = "-1") Integer statusWork
            , @RequestParam(value = "fromAmount", required = false) BigDecimal fromAmount
            , @RequestParam(value = "toAmount", required = false) BigDecimal toAmount
            , Pageable pageable) {
        try {
                Instant fromDocDateInstant = DateTimeUtils.convertStringToInstant(fromDocDate);
                Instant toDocDateInstant = DateTimeUtils.convertStringToInstant(toDocDate);
                Instant fromPostingDateInstant = DateTimeUtils.convertStringToInstant(fromPostingDate);
                Instant toPostingDateInstant = DateTimeUtils.convertStringToInstant(toPostingDate);
            return ResponseUtils.handlerSuccess(service.searchAllDocument(cid, uid, processSearchString(search), transactionTypeIds, transactionStages, fromDocDateInstant, toDocDateInstant, fromPostingDateInstant, toPostingDateInstant, assetTypes, assetId, statusWork, fromAmount, toAmount, pageable));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/check-account-transaction")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "check account transaction"
            , description = "check account transaction"
            , tags = {"CheckAccountTransaction"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity checkAccountInTransaction(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody List<Long> ids
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.accountInTransaction(cid, uid, ids));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }



    @PostMapping(value = "/import"
            , consumes = {MediaType.APPLICATION_JSON_VALUE,
            MediaType.MULTIPART_FORM_DATA_VALUE, MediaType.APPLICATION_OCTET_STREAM_VALUE},
            produces = {"application/json"})
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Import FaTrans from excel",
            description = "Import FaTrans from excel")
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    public ResponseEntity importFaTrans(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @RequestPart(value = "file") MultipartFile file) throws IOException {
        try {
            Class<FaTransHeader> model = FaTransHeader.class;
            Class<FaTransHeaderReq> dtoClass = FaTransHeaderReq.class;

            Class<FaTransDetails> modelDetail = FaTransDetails.class;
            Class<FaTransDetailsReq> dtoDetailClas = FaTransDetailsReq.class;

            Map<Object, Object> objectMapHeader = new HashMap<>();
            objectMapHeader.put(model, dtoClass);

            Map<Object, Object> objectMapDetail = new HashMap<>();
            objectMapDetail.put(modelDetail,dtoDetailClas);
            service.importFaTrans(cid, uid, file, objectMapHeader,objectMapDetail);
            return ResponseUtils.handlerSuccess();
        } catch (Exception exception) {
            return ResponseUtils.handlerException(exception);
        }
    }

    @PostMapping("/check-period")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "check Period"
            , description = "check Period"
            , tags = {"Period"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity checkPeriod(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            ,@RequestBody Map<String, Object> payload
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.checkPeriod(cid, uid, payload));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }


    @PostMapping(value = "/report-fixed-assets")  // bao cao tang giam TSCD
    @ActionMapping(action = Permission.VIEW)
    public ResponseEntity fixedAssetsReport(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @RequestBody ToolAllocationReportRequest request) {
        try {
            return ResponseUtils.handlerSuccess(service.fixedAssetsReport(cid, uid, request));
        } catch (Exception exception) {
            return ResponseUtils.handlerException(exception);
        }
    }


    @PostMapping("/asset-tracking-report")
    @ActionMapping(action = Permission.VIEW)
    protected ResponseEntity assetTrackingReport(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody AssetTrackingReportRequest request) {
        try {
            return ResponseUtils.handlerSuccess(service.assetTrackingReport(cid, uid, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/asset-tracking-report/print")
    @ActionMapping(action = Permission.VIEW)
    protected ResponseEntity printAssetTrackingReport(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestPart(value = "request") String request
            , @RequestPart(value = "file", required = false) MultipartFile file) {
        try {
            return service.export(cid, uid, request, file, "pdf");
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/asset-tracking-report/export")
    @ActionMapping(action = Permission.VIEW)
    protected ResponseEntity exportAssetTrackingReport(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestPart(value = "request") String request
            , @RequestPart(value = "file", required = false) MultipartFile file) {
        try {
            return service.export(cid, uid, request, file, "excel");
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/create-hcm")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Create FaTransHeader with mutil Items"
            , description = "Create FaTransHeader with mutil Items"
            , tags = {"FaTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity createHcm(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody CreateFaTransHeader request) {
        try {
            return ResponseUtils.handlerSuccess(service.createHcm(cid, uid, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/create-multi-by-asset")
    @ActionMapping(action = Permission.CREATE)
    protected ResponseEntity createMultiByAsset(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody @Valid CreateFaTransHeaderDTO request) {
        try {
            return ResponseUtils.handlerSuccess(service.createMulrequesttiByAsset(cid, uid, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("get-by-asset-ids")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View FaTransHeaders by asset id "
            , description = "Get FaTransHeaders by assetIds"
            , tags = {"FaTransHeader"}
    )

    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    public ResponseEntity getByAssetIds(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(required = false) String uid,
            @RequestBody List<Long> assetIds) {
        try {
            return ResponseUtils.handlerSuccess(service.getListByAssetIds(cid, uid, assetIds));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PutMapping("/update-by-document-numbers")
    @ActionMapping(action = Permission.CREATE)
    @Operation(
            summary = "Update FaTransHeader with multiple document numbers",
            description = "Update multiple FaTransHeader records by document numbers",
            tags = {"FaTransHeader"}
    )
    @Parameter(
            in = ParameterIn.HEADER,
            description = "Addition Key to bypass authentication",
            name = "key",
            schema = @Schema(implementation = String.class)
    )
    public ResponseEntity<?> updateByDocumentNumbers(
            @Parameter(description = "Company ID") @RequestHeader("cid") Long cid,
            @Parameter(description = "User ID") @RequestHeader("uid") String uid,
            @RequestBody List<FaTransHeaderDTO> request
    ) {
        try {
            List<FaTransHeaderDTO> result = service.updateByDocumentNumbers(cid, uid, request);
            return ResponseUtils.handlerSuccess(result);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PutMapping("/change-state/{id}/{status}")
    @ActionMapping(action = Permission.UPDATE)
    ResponseEntity<?> changeStatus(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @Parameter(description = "Path Variable ID") @PathVariable("id") Long id,
            @Parameter(description = "Path Variable Status") @PathVariable("status") String state
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.changeStatus(cid, uid, id, state));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PutMapping("/send-request/{id}/{state}")
    @ActionMapping(action = Permission.VIEW)
    public ResponseEntity<?> sendRequest(@RequestHeader(name = "cid") Long cid,
                                         @RequestHeader(name = "uid") String uid,
                                         @RequestHeader(value = "Accept-Language",defaultValue = "") String locale,
                                         @PathVariable("id") Long id,
                                         @PathVariable("state") Integer state,
                                         @RequestParam(value = "include",defaultValue = "") Set<String> include,
                                         @RequestBody FaTransHeaderDTO req) {
        try {
            req.setLocale(locale);
            return ResponseUtils.handlerSuccess(this.service.sendRequest(cid, id, uid, state, req, include));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/finish-request")
    @ActionMapping(action = Permission.UPDATE)
    protected ResponseEntity<?> finishRequest(@RequestHeader(name = "cid") Long cid
            , @RequestHeader(name = "uid") String uid
            , @RequestParam(value = "state") int state
            , @RequestBody Map<String, Object> data) {
        try {
            service.finishRequest(cid,uid,data,state);
            return ResponseUtils.handlerSuccess();
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

//    @GetMapping("/byProcessInstance/{id}")
//    @ActionMapping(action = Permission.VIEW)
//    protected ResponseEntity<?> get(@RequestHeader(name = "cid") Long cid
//            , @RequestHeader(name = "uid") String uid
//            , @PathVariable(value = "id") Long id) {
//        try {
//            Long formId = service.getByProcessInstance(cid, uid, id);
//            return ResponseUtils.handlerSuccess(formId);
//        } catch (Exception ex) {
//            return ResponseUtils.handlerException(ex);
//        }
//    }


    @PostMapping("/import")
    @Operation(summary = "Import data from list", description = "Import data from list of DTOs using optimized code generation")
    public ResponseEntity<?> importFromList(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Payload Batch") @RequestBody List<FaTransHeaderBatch> raws
    ) {
        try {
            Map<String, Object> result = service.importHeaders(cid, uid, raws);
            return ResponseUtils.handlerSuccess(result);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/count-task")
    protected ResponseEntity<?> countTask(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.countTask(RequestContext.of(cid, uid)));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

}

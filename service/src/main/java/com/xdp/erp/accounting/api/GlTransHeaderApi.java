package com.xdp.erp.accounting.api;

import com.xdp.erp.accounting.handler.ReSyncHandlerAp;
import com.xdp.erp.accounting.handler.ReSyncHandlerMd;
import com.xdp.erp.accounting.service.CreateMultiApTransHeaderWfDTO;
import com.xdp.erp.accounting.share.dto.*;
import com.xdp.erp.accounting.request.CancelMultiTransHeaderRequest;
import com.xdp.erp.accounting.request.GLGeneralLedgerReq;
import com.xdp.erp.accounting.request.oldMd.ApproveTransactionRequest;
import com.xdp.erp.accounting.service.GlTransHeaderService;
import com.xdp.erp.accounting.service.export.GLTransHeaderService;
import com.xdp.erp.accounting.utils.MapUtils;

import com.xdp.kafka.dto.EventRequest;
import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.dto.RequestContext;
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
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.xdp.erp.accounting.utils.DateTimeUtils;
import static com.xdp.erp.accounting.utils.DateTimeUtils.normalizeFromDate;
import static com.xdp.erp.accounting.utils.DateTimeUtils.normalizeToDateExclusive;

@RestController
@RequestMapping("gl-trans-header")
@RequiredArgsConstructor
@Tag(name = "GL Trans Header API", description = "GLTransHeaderAPI")
public class GlTransHeaderApi {
    private final GlTransHeaderService service;
    private final GLTransHeaderService glService;
    private final ReSyncHandlerMd reSyncHandlerMd;
    private final ReSyncHandlerAp reSyncHandlerAp;

    @GetMapping("/search")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Search all Transaction with type"
            , description = "Search all Transaction "
            , tags = {"GlTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity search(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid

            , @RequestParam(value = "search", defaultValue = "#") String search
            , @RequestParam(value = "transactionTypeIds", defaultValue = "0") String transactionTypeIds
            , @RequestParam(value = "currencyIds", defaultValue = "0") String currencyIds
            , @RequestParam(value = "transactionStages", defaultValue = "0") String transactionStages
            , @RequestParam(value = "cancelStatuses", defaultValue = "0,1,2,3") String cancelStatuses
            , @RequestParam(value = "fromDate", required = false) String fromDate
            , @RequestParam(value = "toDate", required = false) String toDate
            , @RequestParam(value = "statusWork", defaultValue = "-1") Integer statusWork
            , @RequestParam(value = "fromAmount", required = false) BigDecimal fromAmount
            , @RequestParam(value = "toAmount", required = false) BigDecimal toAmount
            , @Parameter(description = "Phân hệ: không truyền = chỉ GL (1), 6 = tất cả phân hệ, giá trị khác = phân hệ đó")
              @RequestParam(value = "moduleId", required = false) Long moduleId
            , @Parameter(description = "Loại hạch toán: 1 = thường, 2 = đảo, 3 = âm, 4 = phân bổ; nhiều giá trị cách nhau dấu phẩy; 0 = tất cả")
              @RequestParam(value = "postingType", defaultValue = "0") String postingType
            , Pageable pageable) {
        try {
            Instant fromDateInstant = DateTimeUtils.convertStringToInstant(fromDate);
            Instant toDateInstant = DateTimeUtils.convertStringToInstant(toDate);
            Page<Map<String, Object>> results = service.search(
                    cid, uid, search, transactionTypeIds, currencyIds, transactionStages, cancelStatuses,
                    normalizeFromDate(fromDateInstant), normalizeToDateExclusive(toDateInstant), statusWork,
                    fromAmount, toAmount, moduleId, postingType, pageable);
            return ResponseUtils.handlerSuccess(results);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/search-by-type")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Search all Transaction with type"
            , description = "Search all Transaction "
            , tags = {"GlTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity searchByType(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid

            , @RequestParam(value = "search", defaultValue = "#") String search
            , @RequestParam(value = "transactionTypeIds", defaultValue = "0") String transactionTypeIds
            , @RequestParam(value = "exchangeRateIds", defaultValue = "0") String exchangeRateIds
            , @RequestParam(value = "transactionStages", defaultValue = "0") String transactionStages
            , @RequestParam(value = "fromDate", required = false) String fromDate
            , @RequestParam(value = "toDate", required = false) String toDate
            , @RequestParam(value = "funcType", defaultValue = "0") Integer funcType
            , Pageable pageable) {
        try {
            Instant fromDateInstant = DateTimeUtils.convertStringToInstant(fromDate);
            Instant toDateInstant = DateTimeUtils.plusDay(DateTimeUtils.convertStringToInstant(toDate), 1);

            Page<Map<String, Object>> results = service.searchByType(
                    cid, uid, search, transactionTypeIds, exchangeRateIds, transactionStages,
                    normalizeFromDate(fromDateInstant), normalizeToDateExclusive(toDateInstant), funcType, pageable);
            return ResponseUtils.handlerSuccess(results);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }


    @PostMapping("")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Create Transaction"
            , description = "Create Transaction"
            , tags = {"GlTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity create(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody CreateGlTransHeader request) {
        try {
            return ResponseUtils.handlerSuccess(service.create(cid, uid, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("test-sync-inv")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Create Transaction"
            , description = "Create Transaction"
            , tags = {"GlTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity syncINV(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody EventRequest<Map<String, Object>> request) {
        try {
            return ResponseUtils.handlerSuccess(reSyncHandlerAp.process(request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }



    @PostMapping("create-or-update-by-trans-header")
    @ActionMapping(action = Permission.CREATE)
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity createBytransHeader(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody GLtransHeaderShareDto request) {
        try {
            return ResponseUtils.handlerSuccess(service.createOrUpdateBytransHeader(cid, uid, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/action/attachment")
    @ActionMapping(action = Permission.UPDATE)
    protected ResponseEntity<?> actionAttachment(@RequestHeader Long cid
            , @RequestHeader String uid
            , @RequestBody Map<String, Object> data) {
        try {
            return ResponseUtils.handlerSuccess(service.actionAttachment(cid, uid, data));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/get-by-func/{funcId}")
    @ActionMapping(action = Permission.CREATE)
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getDetail(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @PathVariable Long funcId) {
        try {
            return ResponseUtils.handlerSuccess(service.getDetail(cid, uid, funcId));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/check-integration")
    @ActionMapping(action = {Permission.CREATE})
    public ResponseEntity checkIntegration(
            @RequestHeader("uid") String uid,
            @RequestHeader("cid") Long cid,
            @RequestBody CreateGlTransHeader payload
    ) throws Exception {
        return ResponseUtils.handlerSuccess(service.checkIntegration(cid, uid, payload));
    }

    @PostMapping("/check-fm/{id}")
    @ActionMapping(action = {Permission.CREATE})
    public ResponseEntity checkFM(
            @RequestHeader("uid") String uid,
            @RequestHeader("cid") Long cid,
            @PathVariable("id") Long id
    ) throws Exception {
        return ResponseUtils.handlerSuccess(service.checkFm(cid, uid, id));
    }


    @PostMapping("/integrate")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Integrate with GL Transactions"
            , description = "Integrate with GL Transactions"
            , tags = {"GlTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity integrate(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody CreateGlTransHeader request) {
        try {
            return ResponseUtils.handlerSuccess(service.createGeneralLedger(cid, uid, request, false));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("create-single-header")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Create TransactionHeader "
            , description = "Create single Transaction"
            , tags = {"GlTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity create(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody GlTransHeaderDTO request) {
        try {
            return ResponseUtils.handlerSuccess(service.createSingleTransactionHeader(cid, uid, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/create-multi")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Create multi TransactionHeader"
            , description = "Create multi TransactionHeader"
            , tags = {"GlTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity createMulti(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody List<CreateGlTransHeader> dto) {
        try {
            return ResponseUtils.handlerSuccess(service.createMulti(cid, uid, dto));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PutMapping("/send-request/create-multi")
    @ActionMapping(action = Permission.VIEW)
    public ResponseEntity<?> sendRequest(@RequestHeader(name = "cid") Long cid,
                                         @RequestHeader(name = "uid") String uid,
                                         @RequestHeader(value = "Accept-Language",defaultValue = "") String locale,
                                         @RequestBody List<CreateMultiApTransHeaderWfDTO> createMultiApTransHeaderWfDTOS) {
        try {
            return ResponseUtils.handlerSuccess(this.service.sendRequest(cid, uid, createMultiApTransHeaderWfDTOS, locale));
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
            , @RequestBody List<CreateGlTransHeader> dto) {
        try {
            return ResponseUtils.handlerSuccess(service.validateImport(cid, uid, dto));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/import")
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
            , @RequestBody List<CreateGlTransHeader> dto) {
        try {
            return ResponseUtils.handlerSuccess(service.importGl(cid, uid, dto));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/edit")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Edit TransactionHeader "
            , description = "Create another Transaction from old transaction"
            , tags = {"GlTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity editFrom(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody CreateGlTransHeader request) {
        try {
            return ResponseUtils.handlerSuccess(service.editFrom(cid, uid, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/change-stage")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Change Stage TransactionHeader "
            , description = "Change Stage TransactionHeader"
            , tags = {"GlTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity approve(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody ApproveTransactionRequest request) {
        try {
            return ResponseUtils.handlerSuccess(service.changeStage(cid, uid, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/mass-change-stage")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Change Stage TransactionHeader "
            , description = "Change Stage TransactionHeader"
            , tags = {"GlTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity massChangeStage(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody List<ApproveTransactionRequest> request) {
        try {
            return ResponseUtils.handlerSuccess(service.massChangeStage(cid, uid, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PutMapping("/{id}")
    @ActionMapping(action = Permission.UPDATE)
    @Operation(summary = "Update TransactionHeader by Id "
            , description = "Update single Transaction, path param is TransactionId"
            , tags = {"GlTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity update(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @Parameter(description = "Path Variable") @PathVariable(value = "id") Long id
            , @RequestBody CreateGlTransHeader dto) {
        try {
            return ResponseUtils.handlerSuccess(service.update(cid, uid, id, dto));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/cancel")
    @ActionMapping(action = Permission.CANCEL)
    @Operation(summary = "Update TransactionHeader by Id "
            , description = "Update single Transaction, path param is TransactionId"
            , tags = {"GlTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity cancel(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestParam(value = "id") Long id
            , @RequestParam(value = "postingTypeId") Integer postingTypeId
            , @RequestParam(value = "stageId") Integer stageId) {
        try {
            return ResponseUtils.handlerSuccess(service.cancel(cid, uid, id, postingTypeId, stageId));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/cancel-multi")
    @ActionMapping(action = Permission.CANCEL)
    @Operation(summary = "Cancel multi GlTransHeader"
            , description = "Tạo chứng từ huỷ nháp (ghi đảo/ghi âm) cho nhiều chứng từ GL, bỏ qua chứng từ lỗi và trả về danh sách thành công/thất bại"
            , tags = {"GlTransHeader"}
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

    @GetMapping("/cancelable-documents")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "List cancelable GlTransHeader"
            , description = "Danh sách chứng từ GL có thể huỷ hàng loạt (cùng điều kiện với cancel-multi, funcType in 0,1,3), lọc theo ngày hạch toán"
            , tags = {"GlTransHeader"}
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
                    cid, normalizeFromDate(fromDateInstant), normalizeToDateExclusive(toDateInstant), pageable));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("{id}")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View Transaction by Id "
            , description = "View single Transaction, path param is TransactionId"
            , tags = {"GlTransHeader"}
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
            , tags = {"GlTransHeader"}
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
            , tags = {"GlTransHeader"}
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

    @GetMapping("/reference")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View Transactions by referenceId and transType "
            , description = "View Transactions by referenceId and transType"
            , tags = {"GlTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getByReferenceId(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestParam(value = "referenceId") Long referenceId
            , @RequestParam(value = "transType") Integer transType) {
        try {
            return ResponseUtils.handlerSuccess(service.listByReferenceId(cid, referenceId, transType));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/get-all")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View All Gl Trans Header "
            , description = "View All Gl Trans Header"
            , tags = {"GlTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getAll(
            @Parameter(description = "Id of Company") @RequestHeader Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestParam(value = "status", defaultValue = "1") Integer status
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.getAll(cid, status));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/get-gl-trans-prepayment")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View All Gl Trans Header For Prepayment "
            , description = "View All Gl For Prepayment"
            , tags = {"GlTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getTransGLPrepayment(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.getTransGLForPrepayment(cid, uid));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/trans-print/{id}")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Print for Gl Trans Ap"
            , description = "Print for Gl Trans Ap"
            , tags = {"GlTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity transPrintAP(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @Parameter(description = "Path Variable") @PathVariable(value = "id") Long id
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.transPrintFormat(cid, uid, id));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/check-tax/{taxId}")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Check Tax Transaction "
            , description = "Check Tax Transaction"
            , tags = {"TransactionItem"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity checkTaxInTransaction(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @PathVariable(value = "taxId") Long taxId
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.checkTaxInTransaction(cid, taxId));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PutMapping("/check-account/{transactionId}")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Check Tax Transaction "
            , description = "Check Tax Transaction"
            , tags = {"TransactionItem"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity checkAccountInTransaction(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody List<Long> taxIds
            , @PathVariable("transactionId") Long transactionId
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.checkAccountInTransaction(cid, taxIds, transactionId));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/exists-by-sobId")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "exists by Sob"
            , description = "exists by Sob"
            , tags = {"TransactionItem"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity existsByCoaId(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestParam(value = "sobId") Long sobId) {
        try {
            return ResponseUtils.handlerSuccess(service.existsByCoaId(cid, uid, sobId));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/sync-cancel")
    @ActionMapping(action = Permission.UPDATE)
    protected ResponseEntity syncCancel(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody GLtransHeaderShareDto payload) {
        try {
            return ResponseUtils.handlerSuccess(service.syncCancel(cid, uid, payload));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }


    @GetMapping("/check-cancel")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "exists by Sob"
            , description = "exists by Sob"
            , tags = {"TransactionItem"}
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

    @PostMapping("/cost-entries/search")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Tim but toan GL cac TK 621/622/627 theo khoang ngay"
            , description = "Dung boi mrp-service (productCost B3.2 - Tong hop CP phat sinh) qua SharedGlCostEntryApi"
            , tags = {"GlTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity searchCostEntries(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody GlCostEntrySearchShareDto request) {
        try {
            return ResponseUtils.handlerSuccess(service.searchCostEntries(cid, uid, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/gl-general-ledger")
    @ActionMapping(action = Permission.VIEW)
    protected ResponseEntity GLGeneralLedger(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody GLGeneralLedgerReq req
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.GLGeneralLedger(cid, uid, req));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/test-scm-inv")
    @ActionMapping(action = Permission.VIEW)
    protected ResponseEntity TestScmInv(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody CreateGlTransHeader req
    ) {
        try {
            service.createGlTransSCM(cid, uid, req);
            return ResponseUtils.handlerSuccess();
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }


    @PostMapping("gl-general-ledger/export")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "export data "
            , description = "export data "
            , tags = {"GL"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity ExportGL(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestParam(value = "attachment") String attachment
            , @RequestParam(value = "file", required = false) MultipartFile file
            , @RequestParam(value = "type") String type
    ) {
        try {
            GLGeneralLedgerReq req = MapUtils.convertMapToClass(attachment, GLGeneralLedgerReq.class);

            return (ResponseEntity) service.ExportGL(cid, uid, req, file, type);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }


//    @PostMapping("/credit-debit/export/{id}")
//    @ActionMapping(action = Permission.VIEW)
//    @Operation(summary = "export"
//            , description = "export"
//            , tags = {"GlTransHeader"}
//    )
//    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
//            , schema = @Schema(implementation = String.class))
//    protected ResponseEntity exportDebitAndCredit(
//            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
//            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
//            , @Parameter(description = "Path Variable") @PathVariable(value = "id") Long id
//            , @RequestParam(value = "file", required = false) MultipartFile file
//            , @RequestParam(value = "type") String type
//    ) {
//        try {
//            return (ResponseEntity) service.exportDebitAndCredit(cid, uid, id, file, type);
//        } catch (Exception ex) {
//            return ResponseUtils.handlerException(ex);
//        }
//    }

    @PostMapping("/update-cancel-import-or-export")
    @ActionMapping(action = Permission.UPDATE)
    @Operation(summary = "Print for Gl Trans Ap"
            , description = "Print for Gl Trans Ap"
            , tags = {"GlTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected void updateCancelImportExport(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @Parameter(description = "Path Variable") @RequestBody Map<String, Object> request
    ) {
        Long cancelId = (Long) request.get("cancelId");
        Long canceledId = (Long) request.get("canceledId");
        service.updateCancelImportExport(cid, uid, cancelId, canceledId);
    }

    @PostMapping("/trans-print/export/{id}")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Print for Gl Trans Ap"
            , description = "Print for Gl Trans Ap"
            , tags = {"GlTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity exportTransPrintAP(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @Parameter(description = "Path Variable") @PathVariable(value = "id") Long id
            , @RequestParam(value = "file", required = false) MultipartFile file
            , @RequestParam(value = "type") String type
    ) {
        try {
            return (ResponseEntity) service.exportTransPrintAP(cid, uid, id, file, type);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

//    @PostMapping("list/export")
//    @ActionMapping(action = Permission.VIEW)
//    @Operation(summary = "export data "
//            , description = "export data "
//            , tags = {"GL"}
//    )
//    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
//            , schema = @Schema(implementation = String.class))
//    protected ResponseEntity ExportListGL(
//            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
//            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
//            , @RequestParam(value = "attachment") String attachment
//            , @RequestParam(value = "file", required = false) MultipartFile file
//            , @RequestParam(value = "type") String type
//    ) {
//        try {
//            return (ResponseEntity) service.ExportListGL(cid, uid, attachment, file, type);
//        } catch (Exception ex) {
//            return ResponseUtils.handlerException(ex);
//        }
//    }

    @PostMapping("general-ledger/export-data")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_GL - List By General Ledger Report - Export Data",
            description = "ERP_GL - List By General Ledger Report - Export Data",
            tags = {"GLTransHeaderAPI"}
    )
    @Parameter(
            in = ParameterIn.HEADER,
            description = "Addition Key to bypass authen",
            name = "key",
            schema = @Schema(implementation = String.class)
    )
    ResponseEntity<?> exportDataReportGeneralLedger(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @Parameter(description = "Param File") @RequestPart(value = "file", required = false) MultipartFile file,
            @Parameter(description = "Param Json Data") @RequestPart(value = "jsonData") String jsonData) {
        try {
            return glService.exportDataReportGeneralLedger(cid, uid, file, jsonData);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("list/export-data")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_GL - List By Transaction Header - Export Data",
            description = "ERP_GL - List By Transaction Header - Export Data",
            tags = {"GLTransHeaderAPI"}
    )
    @Parameter(
            in = ParameterIn.HEADER,
            description = "Addition Key to bypass authen",
            name = "key",
            schema = @Schema(implementation = String.class)
    )
    ResponseEntity<?> exportDataTransactionHeader(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @Parameter(description = "Param File") @RequestPart(value = "file", required = false) MultipartFile file,
            @Parameter(description = "Param Json Data") @RequestPart(value = "jsonData") String jsonData) {
        try {
            return glService.exportDataTransactionHeader(cid, uid, file, jsonData);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("list/export-data-v2")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_GL - List By Transaction Header - Export Data",
            description = "ERP_GL - List By Transaction Header - Export Data",
            tags = {"GLTransHeaderAPI"}
    )
    @Parameter(
            in = ParameterIn.HEADER,
            description = "Addition Key to bypass authen",
            name = "key",
            schema = @Schema(implementation = String.class)
    )
    ResponseEntity<?> exportDataTransactionHeaderV2(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @Parameter(description = "Param File") @RequestPart(value = "file", required = false) MultipartFile file,
            @Parameter(description = "Param Json Data") @RequestPart(value = "jsonData") String jsonData) {
        try {
            return glService.exportDataTransactionHeaderV2(cid, uid, file, jsonData);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/find-all")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View All Gl Trans Header "
            , description = "View All Gl Trans Header"
            , tags = {"GlTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected List<GlTransHeaderDTO> findAll(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
    ) {
        return service.findAll(cid);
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
                                         @RequestBody GlTransHeaderDTO req) {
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

    @PostMapping("/finish-request/multi")
    @ActionMapping(action = Permission.UPDATE)
    protected ResponseEntity<?> finishRequestMulti(@RequestHeader(name = "cid") Long cid
            , @RequestHeader(name = "uid") String uid
            , @RequestParam(value = "state") int state
            , @RequestBody Map<String, Object> data) {
        try {
            List<Long> rootIds = ((List<?>) data.getOrDefault("rootIds", List.of()))
                    .stream()
                    .map(id -> Long.parseLong(id.toString()))
                    .toList();
            return ResponseUtils.handlerSuccess(service.finishRequestMulti(cid, uid, rootIds, state));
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

    @PostMapping("/byAccountPrepayment")
    @ActionMapping(action = Permission.UPDATE)
    protected ResponseEntity<?> byAccountPrepayment(@RequestHeader(name = "cid") Long cid
            , @RequestParam(value = "search", defaultValue = "#") String search
            , @RequestHeader(name = "uid") String uid
            , @RequestBody GlTransDetailsDTO data) {
        try {
            return ResponseUtils.handlerSuccess(service.findByAccountPrepayment(cid,uid,data, search));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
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

    @GetMapping("/mirage-request/{id}")
    @ActionMapping(action = Permission.UPDATE)
    public ResponseEntity<?> mirageRequest(
            @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @RequestHeader(name = "uid", defaultValue = "") String uid,
            @PathVariable Long id) {
        try {
            service.mirageRequest(RequestContext.of(cid, uid), id);
            return ResponseUtils.handlerSuccess();
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/print-credit/{id}")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Print-debit"
            , description = "Print-debit"
            , tags = {"Print-debit"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity PrintCredit(
            @Parameter(description = "Id of Company") @RequestHeader Long cid
            , @Parameter(description = "Id of User") @RequestHeader String uid
            , @PathVariable("id") Long id
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.PrintDebitAndCredit(cid, uid, id));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/print-debit/{id}")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Print-debit"
            , description = "Print-debit"
            , tags = {"Print-debit"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity PrintDebit(
            @Parameter(description = "Id of Company") @RequestHeader Long cid
            , @Parameter(description = "Id of User") @RequestHeader String uid
            , @PathVariable("id") Long id
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.PrintDebitAndCredit(cid, uid, id));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }


}

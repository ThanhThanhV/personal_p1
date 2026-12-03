package com.xdp.erp.accounting.api;

import com.xdp.erp.accounting.dto.ApTransHeaderDTO;
import com.xdp.erp.accounting.request.ApInvoicePaymentRequestLinkRequest;
import com.xdp.erp.accounting.request.ApInvoicesToPayRequest;
import com.xdp.erp.accounting.request.ApListByTypeRequest;
import com.xdp.erp.accounting.service.ApInvoicesToPayService;
import com.xdp.erp.accounting.request.ApTransHeaderFilterReq;
import com.xdp.erp.accounting.request.CancelMultiTransHeaderRequest;
import com.xdp.erp.accounting.request.CreateApTransHeader;
import com.xdp.erp.accounting.request.CreateApTransHeaderDTO;
import com.xdp.erp.accounting.request.oldMd.ApproveRequest;
import com.xdp.erp.accounting.service.ApTransHeaderService;
import com.xdp.erp.accounting.service.CreateMultiApTransHeaderWfDTO;
import com.xdp.erp.accounting.service.export.APTransHeaderService;
import com.xdp.erp.accounting.service.print.TransHeaderPrintService;
import com.xdp.erp.accounting.share.dto.DeleteDTO;
import com.xdp.erp.accounting.utils.DateTimeUtils;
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

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.xdp.erp.accounting.utils.DateTimeUtils.normalizeFromDate;
import static com.xdp.erp.accounting.utils.DateTimeUtils.normalizeToDateExclusive;
import static com.xdp.erp.accounting.utils.SqlUtil.processSearchString;
@RestController
@RequestMapping("ap-trans-header")
@RequiredArgsConstructor
@Tag(name = "Ap Trans Header", description = "Ap Trans Header ")
public class ApTransHeaderApi {
    private final ApTransHeaderService service;
    private final APTransHeaderService apService;
    private final TransHeaderPrintService printService;
    private final ApInvoicesToPayService invoicesToPayService;

    @GetMapping("/search")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Search all Ap Transaction with type"
            , description = "Search all Ap Transaction "
            , tags = {"ApTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity search(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid

            , @RequestParam(value = "search", defaultValue = "#") String search
            , @RequestParam(value = "transactionTypeIds", defaultValue = "0") String transactionTypeIds
            , @RequestParam(value = "fromCurrencyIds", defaultValue = "0") String fromCurrencyIds
            , @RequestParam(value = "transactionStages", defaultValue = "0") String transactionStages
            , @RequestParam(value = "fromDate", required = false) String fromDate
            , @RequestParam(value = "toDate", required = false) String toDate
            , @RequestParam(value = "vendorId", defaultValue = "-1") Long vendorId
            , Pageable pageable) {
        try {
            Instant fromDateInstant = DateTimeUtils.convertStringToInstant(fromDate);
            Instant toDateInstant = DateTimeUtils.convertStringToInstant(toDate);
            Page<Map<String, Object>> results = service.search(
                    cid, processSearchString(search.trim()), transactionTypeIds, fromCurrencyIds, transactionStages,
                    normalizeFromDate(fromDateInstant), normalizeToDateExclusive(toDateInstant), vendorId, pageable);
            return ResponseUtils.handlerSuccess(results);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/search/all")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Search all ApTrans with vendorId"
            , description = "Search all ApTrans with vendorId "
            , tags = {"ApTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity searchAllDocument(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid

            , @RequestParam(value = "search", defaultValue = "#") String search
            , @RequestParam(value = "vendorId", defaultValue = "-1") Long vendorId
            , @RequestParam(value = "fromDate", required = false) String fromDate
            , @RequestParam(value = "toDate", required = false) String toDate
            , @RequestParam(value = "transStageIds", defaultValue = "0") String transStageIds
            , Pageable pageable) {
        try {
            Instant fromDateInstant = DateTimeUtils.convertStringToInstant(fromDate);
            Instant toDateInstant = DateTimeUtils.convertStringToInstant(toDate);
            return ResponseUtils.handlerSuccess(service.searchAllDocument(
                    cid, uid, vendorId,
                    normalizeFromDate(fromDateInstant), normalizeToDateExclusive(toDateInstant), processSearchString(search.trim()), transStageIds, pageable));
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

    @PostMapping("/filter-document")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Search all ApTrans with vendorId"
            , description = "Search all ApTrans with vendorId "
            , tags = {"ApTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity filterDocument(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestParam(value = "statusWork", defaultValue = "-1") Integer statusWork
            , @RequestBody ApTransHeaderFilterReq request
            , Pageable pageable) {
        try {

            return ResponseUtils.handlerSuccess(service.filterDocument(cid, uid, request, statusWork, pageable));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/list")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Search all Transaction with type"
            , description = "Search all Transaction "
            , tags = {"ApTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity list(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @Parameter(description = "VendorId") @RequestParam(value = "vendorId", defaultValue = "0") Long vendorId) {
        try {
            List<Map<String, Object>> results = service.list(cid, vendorId);
            return ResponseUtils.handlerSuccess(results);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }


    @PostMapping("")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Create ArTransHeader with mutil Items"
            , description = "Create single Transaction"
            , tags = {"ApTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity create(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody CreateApTransHeaderDTO request) {
        try {
            return ResponseUtils.handlerSuccess(service.create(cid, uid, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("check/sync-from-scm")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Check sync from scm"
            , description = "Create single Transaction"
            , tags = {"ApTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity checkSyncFromScm(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody EventRequest<Map<String, Object>> request) {
        try {
            return ResponseUtils.handlerSuccess(service.checkSyncFromScm(cid, uid, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }


    @PutMapping("/update-asset-id-by-ids")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Update ArTransHeader with mutil Items"
            , description = "Update single Transaction"
            , tags = {"ApTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity updateAssetIdByIds(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody Map<String, Object> request) {
        try {
            return ResponseUtils.handlerSuccess(service.updateAssetIdByIds(cid, uid, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/check-integration")
    @ActionMapping(action = {Permission.CREATE})
    public ResponseEntity checkIntegration(
            @RequestHeader("uid") String uid,
            @RequestHeader("cid") Long cid,
            @RequestBody CreateApTransHeaderDTO payload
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

//    @GetMapping("/get-by-process")
//    @ActionMapping(action = Permission.VIEW)
//    @Operation(summary = "List of invoice documents Report"
//            , description = "List of invoice documents Report"
//            , tags = {"ApTransHeader"}
//    )
//    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
//            , schema = @Schema(implementation = String.class))
//    protected ResponseEntity getByProcess(
//            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
//            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
//            , @RequestParam(value = "processId", required = true) Long processId
//    ) {
//        try {
//            ;
//            return ResponseUtils.handlerSuccess(service.getByProcess(cid, uid, processId));
//        } catch (Exception ex) {
//            return ResponseUtils.handlerException(ex);
//        }
//    }


    @PostMapping("/process-create")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Create ArTransHeader with mutil Items"
            , description = "Create single Transaction"
            , tags = {"ApTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity ProcessCreate(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody Map<String, Object> request) {
        // Payload: { "paymentRequestId": <id đề nghị thanh toán bên eoffice> }
        try {
            var result = service.processCreate(cid, uid, request);
            service.checkLogError(String.valueOf(request), "success");
            return ResponseUtils.handlerSuccess(result);
        } catch (Exception ex) {
            service.checkLogError(String.valueOf(request), ex.toString());
            return ResponseUtils.handlerException(ex);
        }
    }

//    @PostMapping("/sync-approve")
//    @ActionMapping(action = Permission.UPDATE)
//    @Operation(summary = "Create ArTransHeader with mutil Items"
//            , description = "Create single Transaction"
//            , tags = {"ApTransHeader"}
//    )
//    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
//            , schema = @Schema(implementation = String.class))
//    protected ResponseEntity syncApprove(
//            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
//            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
//            , @RequestBody Map<String, Object> request) {
//        try {
//            service.syncApprove(cid, uid, request);
//            service.checkLogError(request.toString(), "success");
//            return ResponseUtils.handlerSuccess();
//        } catch (Exception ex) {
//            return ResponseUtils.handlerException(ex);
//        }
//    }

//    @PostMapping("/sync-reject")
//    @ActionMapping(action = Permission.UPDATE)
//    @Operation(summary = "Create ArTransHeader with mutil Items"
//            , description = "Create single Transaction"
//            , tags = {"ApTransHeader"}
//    )
//    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
//            , schema = @Schema(implementation = String.class))
//    protected ResponseEntity syncReject(
//            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
//            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
//            , @RequestBody Map<String, Object> request) {
//        try {
//            service.syncReject(cid, uid, request);
//            service.checkLogError(request.toString(), "success");
//            return ResponseUtils.handlerSuccess();
//        } catch (Exception ex) {
//            return ResponseUtils.handlerException(ex);
//        }
//    }

//    @PostMapping("/sync-waiting")
//    @ActionMapping(action = Permission.UPDATE)
//    @Operation(summary = "Create ArTransHeader with mutil Items"
//            , description = "Create single Transaction"
//            , tags = {"ApTransHeader"}
//    )
//    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
//            , schema = @Schema(implementation = String.class))
//    protected ResponseEntity syncWaiting(
//            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
//            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
//            , @RequestBody Map<String, Object> request) {
//        try {
//            service.syncWaiting(cid, uid, request);
//            service.checkLogError(request.toString(), "success");
//            return ResponseUtils.handlerSuccess();
//        } catch (Exception ex) {
//            return ResponseUtils.handlerException(ex);
//        }
//    }

    @PostMapping("/create-single-header")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Create ArTransHeader "
            , description = "Create single Transaction"
            , tags = {"ApTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity createSingleHeader(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody ApTransHeaderDTO request) {
        try {
            return ResponseUtils.handlerSuccess(service.createSingleApTransHeader(cid, uid, request, null));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/create-multi")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Create multi ArTransHeader"
            , description = "Create multi ArTransHeader"
            , tags = {"ApTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity createMulti(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody List<CreateApTransHeaderDTO> dto) {
        try {
            return ResponseUtils.handlerSuccess(service.createMulti(cid, uid, dto));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/change-stage")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Change Stage ArTransHeader "
            , description = "Change Stage ArTransHeader"
            , tags = {"ApTransHeader"}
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
    @Operation(summary = "Change Stage ArTransHeader "
            , description = "Change Stage ArTransHeader"
            , tags = {"ApTransHeader"}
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

    @GetMapping("/cancelable-documents")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "List cancelable ApTransHeader"
            , description = "Danh sách chứng từ AP có thể huỷ hàng loạt (cùng điều kiện với cancel-multi), lọc theo ngày hạch toán"
            , tags = {"ApTransHeader"}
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

    @PostMapping("/cancel-multi")
    @ActionMapping(action = Permission.CANCEL)
    @Operation(summary = "Cancel multi ApTransHeader"
            , description = "Tạo chứng từ huỷ nháp (ghi đảo/ghi âm) cho nhiều chứng từ AP, bỏ qua chứng từ lỗi và trả về danh sách thành công/thất bại"
            , tags = {"ApTransHeader"}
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

    @PostMapping("/invoices-to-pay")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Danh sách hoá đơn cần thanh toán"
            , description = "Hoá đơn NCC đã duyệt còn phải trả (chưa thanh toán / thanh toán một phần), nhóm theo nhà cung cấp"
            , tags = {"ApTransHeader"}
    )
    protected ResponseEntity<?> invoicesToPay(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody(required = false) ApInvoicesToPayRequest request
    ) {
        try {
            return ResponseUtils.handlerSuccess(invoicesToPayService.search(cid, uid, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/invoices-to-pay/payment-requests/status")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Trạng thái tạo chứng từ thanh toán của các đề nghị thanh toán"
            , description = "Body: { paymentRequestIds: [...] }. Dùng cho nút Tạo thanh toán ở danh sách đề nghị đã phê duyệt"
            , tags = {"ApTransHeader"}
    )
    protected ResponseEntity<?> paymentRequestStatuses(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @RequestBody Map<String, Object> request
    ) {
        try {
            List<Long> ids = new java.util.ArrayList<>();
            Object raw = request == null ? null : request.get("paymentRequestIds");
            if (raw instanceof java.util.Collection<?> list) {
                for (Object x : list) {
                    Long id = com.xdp.erp.accounting.utils.SqlUtil.toLong(x);
                    if (id != null) {
                        ids.add(id);
                    }
                }
            }
            return ResponseUtils.handlerSuccess(invoicesToPayService.paymentRequestStatuses(cid, ids));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/invoices-to-pay/payment-request-links/check")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Kiểm tra trước khi tạo đề nghị thanh toán"
            , description = "Hoá đơn còn mở và số tiền không vượt số còn có thể đề nghị; gọi trước khi tạo đề nghị bên eoffice. "
            + "Nhận được hoá đơn của nhiều nhà cung cấp. Trả kết quả đạt / không đạt và lỗi của từng dòng, nhóm theo "
            + "nhà cung cấp + loại tiền (mỗi nhóm là một đề nghị sẽ tạo) để hiện popup xem trước; valid = true khi mọi dòng đạt"
            , tags = {"ApTransHeader"}
    )
    protected ResponseEntity<?> checkPaymentRequest(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody ApInvoicePaymentRequestLinkRequest request
    ) {
        try {
            return ResponseUtils.handlerSuccess(invoicesToPayService.checkPaymentRequest(cid, uid, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/invoices-to-pay/payment-request-links")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Lưu liên kết hoá đơn - đề nghị thanh toán"
            , description = "Gọi sau khi tạo đề nghị thanh toán (eoffice advance-payment) thành công, với id đề nghị trả về"
            , tags = {"ApTransHeader"}
    )
    protected ResponseEntity<?> linkPaymentRequest(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody ApInvoicePaymentRequestLinkRequest request
    ) {
        try {
            return ResponseUtils.handlerSuccess(invoicesToPayService.linkPaymentRequest(cid, uid, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/list-by-type")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "List by vendor Id"
            , description = "List by vendor Id "
            , tags = {"ApTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity listByCustomerId(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody ApListByTypeRequest request
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.listByVendorIdAndType(cid, uid, request.getVendorIds(), request.getAccountIds(), request.getCurrencyId(),
                    request.getFromDate(), request.getToDate(), request.getKeyword(), request.getMaxAmount()));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }


    @PutMapping("/{id}")
    @ActionMapping(action = Permission.UPDATE)
    @Operation(summary = "Update ArTransHeader by Id "
            , description = "Update single Transaction, path param is TransactionId"
            , tags = {"ApTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity update(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @Parameter(description = "Path Variable") @PathVariable(value = "id") Long id
            , @RequestBody CreateApTransHeaderDTO dto) {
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
            , tags = {"ApTransHeader"}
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
            , tags = {"ApTransHeader"}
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
            , tags = {"ApTransHeader"}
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

    @GetMapping("/search-ap-vendor")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Search all ap trans vendor"
            , description = "Search all ApTrans with vendorCode or vendorId "
            , tags = {"ApTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity searchApVendor(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestParam(value = "search", defaultValue = "#", required = false) String search
            , @RequestParam(value = "vendorIds", required = false) String vendorIdStr
            , Pageable pageable) {
        try {
            return ResponseUtils.handlerSuccess(service.searchApVendor(cid, uid, vendorIdStr, search.trim(), pageable));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/list-aged-trial-balance")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "List by Aged Trial Balance Report"
            , description = "List by Aged Trial Balance Report"
            , tags = {"ApTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity listAgedTrialBalance(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @Parameter(description = "accountIds") @RequestParam String accountIds
            , @RequestParam(value = "vendorIds", required = false, defaultValue = "0") String vendorIds
            , @RequestParam(value = "toDate", required = false) String toDate
            , @Parameter(description = "Trạng thái thanh toán: UNPAID / PAID_LATE, trống = tất cả")
              @RequestParam(value = "paymentStatus", required = false) String paymentStatus
            , @Parameter(description = "Múi giờ của người dùng, vd Asia/Bangkok") @RequestHeader(value = "tz", required = false) String tz
    ) {
        try {
            ZoneId zone = DateTimeUtils.resolveZone(tz);
            Instant toDateInstant = DateTimeUtils.convertStringToInstant(toDate, zone);
            return ResponseUtils.handlerSuccess(service.listAgedTrialBalance(cid, uid, vendorIds, accountIds, toDateInstant, zone, paymentStatus));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/list-of-invoice-documents")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "List of invoice documents Report"
            , description = "List of invoice documents Report"
            , tags = {"ApTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity listOfInvoiceDocuments(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestParam(value = "fromDate", required = false) String fromDate
            , @RequestParam(value = "toDate", required = false) String toDate
            , @RequestParam(value = "fromDateInvoice", required = false) String fromDateInvoice
            , @RequestParam(value = "toDateInvoice", required = false) String toDateInvoice
    ) {
        try {
            Instant fromDateInstant = DateTimeUtils.convertStringToInstant(fromDate);
            Instant toDateInstant = DateTimeUtils.convertStringToInstant(toDate);

            Instant fromDateInvoiceInstant = DateTimeUtils.convertStringToInstant(fromDateInvoice);
            Instant toDateInvoiceInstant = DateTimeUtils.plusDay(DateTimeUtils.convertStringToInstant(toDateInvoice), 1);

            return ResponseUtils.handlerSuccess(service.listOfInvoiceDocumentsReport(cid, uid,
                    normalizeFromDate(fromDateInstant), normalizeToDateExclusive(toDateInstant), normalizeFromDate(fromDateInvoiceInstant), normalizeToDateExclusive(toDateInvoiceInstant)));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/trial-balance-detail")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Trial Balance Detail Report"
            , description = "Trial Balance Detail Report"
            , tags = {"ApTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity trialBalanceDetail(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @Parameter(description = "accountIds") @RequestParam(value = "accountIds", defaultValue = "") String accountIds
            , @Parameter(description = "offsetAccountIds") @RequestParam(value = "offsetAccountIds", required = false, defaultValue = "") String offsetAccountIds
            , @RequestParam(value = "vendorIds", required = false, defaultValue = "") String vendorIds
            , @RequestParam(value = "vendorId", required = false, defaultValue = "0") Long vendorId
            , @Parameter(description = "search theo diễn giải hoặc số hoá đơn") @RequestParam(value = "search", required = false, defaultValue = "") String search
            , @RequestParam(value = "fromDate", required = false) String fromDate
            , @RequestParam(value = "toDate", required = false) String toDate
    ) {
        try {
            Instant fromDateInstant = DateTimeUtils.convertStringToInstant(fromDate);
            Instant toDateInstant = DateTimeUtils.convertStringToInstant(toDate);
            return ResponseUtils.handlerSuccess(service.trialBalanceReport(cid, uid, vendorIds, vendorId, accountIds, offsetAccountIds, search,
                    normalizeFromDate(fromDateInstant), normalizeToDateExclusive(toDateInstant)));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/trial-balance-detail-currency")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Trial Balance Detail Report By Currency"
            , description = "Sổ chi tiết công nợ phải trả theo ngoại tệ"
            , tags = {"ApTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity trialBalanceDetailCurrency(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @Parameter(description = "accountIds") @RequestParam(value = "accountIds", defaultValue = "") String accountIds
            , @Parameter(description = "offsetAccountIds") @RequestParam(value = "offsetAccountIds", required = false, defaultValue = "") String offsetAccountIds
            , @RequestParam(value = "vendorIds", required = false, defaultValue = "") String vendorIds
            , @RequestParam(value = "vendorId", required = false, defaultValue = "0") Long vendorId
            , @Parameter(description = "Loại tiền (bỏ trống = tất cả, kể cả tiền hạch toán)") @RequestParam(value = "currencyId", required = false) Long currencyId
            , @Parameter(description = "search theo diễn giải hoặc số hoá đơn") @RequestParam(value = "search", required = false, defaultValue = "") String search
            , @RequestParam(value = "fromDate", required = false) String fromDate
            , @RequestParam(value = "toDate", required = false) String toDate
    ) {
        try {
            Instant fromDateInstant = DateTimeUtils.convertStringToInstant(fromDate);
            Instant toDateInstant = DateTimeUtils.convertStringToInstant(toDate);
            return ResponseUtils.handlerSuccess(service.trialBalanceCurrencyReport(cid, uid, vendorIds, vendorId, accountIds, offsetAccountIds, currencyId, search,
                    normalizeFromDate(fromDateInstant), normalizeToDateExclusive(toDateInstant)));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    
    @GetMapping("/purchase-payable-item-detail")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Sổ chi tiết công nợ phải trả theo mặt hàng"
            , description = "Báo cáo sổ chi tiết công nợ phải trả theo từng mặt hàng cho SCM-PO"
            , tags = {"ApTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity purchasePayableItemDetail(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @Parameter(description = "accountIds") @RequestParam(value = "accountIds", defaultValue = "") String accountIds
            , @Parameter(description = "offsetAccountIds") @RequestParam(value = "offsetAccountIds", required = false, defaultValue = "") String offsetAccountIds
            , @RequestParam(value = "vendorIds", required = false, defaultValue = "") String vendorIds
            , @RequestParam(value = "vendorId", required = false, defaultValue = "0") Long vendorId
            , @Parameter(description = "search theo diễn giải hoặc số hoá đơn") @RequestParam(value = "search", required = false, defaultValue = "") String search
            , @RequestParam(value = "fromDate", required = false) String fromDate
            , @RequestParam(value = "toDate", required = false) String toDate
    ) {
        try {
            Instant fromDateInstant = DateTimeUtils.convertStringToInstant(fromDate);
            Instant toDateInstant = DateTimeUtils.convertStringToInstant(toDate);
            return ResponseUtils.handlerSuccess(service.purchasePayableItemDetailReport(cid, uid, vendorIds, vendorId, accountIds, offsetAccountIds, search,
                    normalizeFromDate(fromDateInstant), toDateInstant));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/accounts-payable-payments")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Accounts Payable Payments Report"
            , description = "Accounts Payable Payments Report"
            , tags = {"ApTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity accountsReceivablePayments(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @Parameter(description = "accountIds") @RequestParam String accountIds
            , @RequestParam(value = "vendorIds", required = false, defaultValue = "0") String vendorIds
            , @RequestParam(value = "fromDate", required = false) String fromDate
            , @RequestParam(value = "toDate", required = false) String toDate
    ) {
        try {
            Instant fromDateInstant = DateTimeUtils.convertStringToInstant(fromDate);
            Instant toDateInstant = DateTimeUtils.convertStringToInstant(toDate);
            return ResponseUtils.handlerSuccess(service.accountsPayablePaymentsReport(cid, uid, vendorIds, accountIds,
                    normalizeFromDate(fromDateInstant), normalizeToDateExclusive(toDateInstant)));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/accounts-payable-payments-ver2")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Accounts Payable Payments Report Ver2"
            , description = "Accounts Payable Payments Report Ver2"
            , tags = {"ApTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity accountsPayablePaymentsReportVer2(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @Parameter(description = "accountIds") @RequestParam String accountIds
            , @Parameter(description = "offsetAccountIds") @RequestParam(value = "offsetAccountIds", required = false, defaultValue = "") String offsetAccountIds
            , @Parameter(description = "search theo documentNumber/description") @RequestParam(value = "search", required = false, defaultValue = "") String search
            , @RequestParam(value = "vendorIds", required = false, defaultValue = "0") String vendorIds
            , @RequestParam(value = "vendorId", required = false, defaultValue = "0") Long vendorId
            , @RequestParam(value = "fromDate", required = false) String fromDate
            , @RequestParam(value = "toDate", required = false) String toDate
    ) {
        try {
            Instant fromDateInstant = DateTimeUtils.convertStringToInstant(fromDate);
            Instant toDateInstant = DateTimeUtils.convertStringToInstant(toDate);
            return ResponseUtils.handlerSuccess(service.accountsPayablePaymentsReportVer3(
                    cid, uid, vendorIds, vendorId, accountIds, offsetAccountIds, search,
                    normalizeFromDate(fromDateInstant), normalizeToDateExclusive(toDateInstant)));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/exists-by-sobId")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "exists by Sob"
            , description = "exists by Sob"
            , tags = {"ApTransHeader"}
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


    @PostMapping("purchase-payable-item-detail/export-data")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_AP - List By Purchase Payable Item Detail - Export Data",
            description = "ERP_AP - List By Purchase Payable Item Detail - Export Data",
            tags = {"ApTransHeaderAPI"}
    )
    @Parameter(
            in = ParameterIn.HEADER,
            description = "Addition Key to bypass authen",
            name = "key",
            schema = @Schema(implementation = String.class)
    )
    ResponseEntity<?> exportDataPurchasePayableItemDetail(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @Parameter(description = "Param File") @RequestPart(value = "file", required = false) MultipartFile file,
            @Parameter(description = "Param Json Data") @RequestPart(value = "jsonData") String jsonData
    ) {
        try {
            return apService.exportDataPurchasePayableItemDetail(cid, uid, file, jsonData);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("trial-balance-detail/export-data")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_AP - List By Trial Balance Detail - Export Data",
            description = "ERP_AP - List By Trial Balance Detail - Export Data",
            tags = {"ApTransHeaderAPI"}
    )
    @Parameter(
            in = ParameterIn.HEADER,
            description = "Addition Key to bypass authen",
            name = "key",
            schema = @Schema(implementation = String.class)
    )
    ResponseEntity<?> exportDataTrialBalance(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @Parameter(description = "Param File") @RequestPart(value = "file", required = false) MultipartFile file,
            @Parameter(description = "Param Json Data") @RequestPart(value = "jsonData") String jsonData
    ) {
        try {
            return apService.exportDataTrialBalanceDetail(cid, uid, file, jsonData);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("trial-balance-detail-currency/export-data")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_AP - Trial Balance Detail By Currency - Export Data",
            description = "Xuất Sổ chi tiết công nợ phải trả theo ngoại tệ (excel/pdf)",
            tags = {"ApTransHeaderAPI"}
    )
    @Parameter(
            in = ParameterIn.HEADER,
            description = "Addition Key to bypass authen",
            name = "key",
            schema = @Schema(implementation = String.class)
    )
    ResponseEntity<?> exportDataTrialBalanceCurrency(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @Parameter(description = "Param File") @RequestPart(value = "file", required = false) MultipartFile file,
            @Parameter(description = "Param Json Data") @RequestPart(value = "jsonData") String jsonData
    ) {
        try {
            return apService.exportDataTrialBalanceDetailCurrency(cid, uid, file, jsonData);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("trial-balance-detail/export-data-grouped")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_AP - List By Trial Balance Detail - Export Data Grouped",
            description = "ERP_AP - List By Trial Balance Detail - Export Data Grouped",
            tags = {"ApTransHeaderAPI"}
    )
    @Parameter(
            in = ParameterIn.HEADER,
            description = "Addition Key to bypass authen",
            name = "key",
            schema = @Schema(implementation = String.class)
    )
    ResponseEntity<?> exportDataTrialBalanceGrouped(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @Parameter(description = "Param File") @RequestPart(value = "file", required = false) MultipartFile file,
            @Parameter(description = "Param Json Data") @RequestPart(value = "jsonData") String jsonData
    ) {
        try {
            return apService.exportDataTrialBalanceGrouped(cid, uid, file, jsonData);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("accounts-payable-payments/export-data")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_AP - List By Account Payable Payment Report - Export Data",
            description = "ERP_AP - List By Account Payable Payment Report - Export Data",
            tags = {"ApTransHeaderAPI"}
    )
    @Parameter(
            in = ParameterIn.HEADER,
            description = "Addition Key to bypass authen",
            name = "key",
            schema = @Schema(implementation = String.class)
    )
    ResponseEntity<?> exportDataAccountPayablePaymentReport(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @Parameter(description = "Param File") @RequestPart(value = "file", required = false) MultipartFile file,
            @Parameter(description = "Param Json Data") @RequestPart(value = "jsonData") String jsonData
    ) {
        try {
            return apService.exportDataAccountPayablePaymentReport(cid, uid, file, jsonData);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("accounts-payable-payments/export-data-detail")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_AP - List By Account Payable Payment Report - Export Data Detail",
            description = "ERP_AP - List By Account Payable Payment Report - Export Data Detail",
            tags = {"ApTransHeaderAPI"}
    )
    @Parameter(
            in = ParameterIn.HEADER,
            description = "Addition Key to bypass authen",
            name = "key",
            schema = @Schema(implementation = String.class)
    )
    ResponseEntity<?> exportDataAccountPayablePaymentReportDetail(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @Parameter(description = "Param File") @RequestPart(value = "file", required = false) MultipartFile file,
            @Parameter(description = "Param Json Data") @RequestPart(value = "jsonData") String jsonData
    ) {
        try {
            return apService.exportDataAccountPayablePaymentReportDetail(cid, uid, file, jsonData);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("list-of-invoice-documents/export-data")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_AP - List By Invoice Documents - Export Data",
            description = "ERP_AP - List By Invoice Documents - Export Data",
            tags = {"ApTransHeaderAPI"}
    )
    @Parameter(
            in = ParameterIn.HEADER,
            description = "Addition Key to bypass authen",
            name = "key",
            schema = @Schema(implementation = String.class)
    )
    ResponseEntity<?> exportDataInvoiceDocuments(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @Parameter(description = "Param File") @RequestPart(value = "file", required = false) MultipartFile file,
            @Parameter(description = "Param Json Data") @RequestPart(value = "jsonData") String jsonData
    ) {
        try {
            return apService.exportDataInvoiceDocuments(cid, uid, file, jsonData);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("list-of-invoice-documents/export-data-detail")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_AP - List By Invoice Documents - Export Data Detail",
            description = "ERP_AP - List By Invoice Documents - Export Data Detail",
            tags = {"ApTransHeaderAPI"}
    )
    @Parameter(
            in = ParameterIn.HEADER,
            description = "Addition Key to bypass authen",
            name = "key",
            schema = @Schema(implementation = String.class)
    )
    ResponseEntity<?> exportDataInvoiceDocumentsDetail(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @Parameter(description = "Param File") @RequestPart(value = "file", required = false) MultipartFile file,
            @Parameter(description = "Param Json Data") @RequestPart(value = "jsonData") String jsonData
    ) {
        try {
            return apService.exportDataInvoiceDocumentsDetail(cid, uid, file, jsonData);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("list-aged-trial-balance/export-data")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_AP - List By Aged Trial Balance - Export Data",
            description = "ERP_AP - List By Aged Trial Balance - Export Data",
            tags = {"ApTransHeaderAPI"}
    )
    @Parameter(
            in = ParameterIn.HEADER,
            description = "Addition Key to bypass authen",
            name = "key",
            schema = @Schema(implementation = String.class)
    )
    ResponseEntity<?> exportDataAgedTrialBalance(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @Parameter(description = "Param File") @RequestPart(value = "file", required = false) MultipartFile file,
            @Parameter(description = "Param Json Data") @RequestPart(value = "jsonData") String jsonData,
            @Parameter(description = "Múi giờ của người dùng, vd Asia/Bangkok") @RequestHeader(value = "tz", required = false) String tz
    ) {
        try {
            return apService.exportDataAgedTrialBalance(cid, uid, file, jsonData, DateTimeUtils.resolveZone(tz));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("list-aged-trial-balance/export-data-detail")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_AP - List By Aged Trial Balance - Export Data Detail",
            description = "ERP_AP - List By Aged Trial Balance - Export Data Detail",
            tags = {"ApTransHeaderAPI"}
    )
    @Parameter(
            in = ParameterIn.HEADER,
            description = "Addition Key to bypass authen",
            name = "key",
            schema = @Schema(implementation = String.class)
    )
    ResponseEntity<?> exportDataAgedTrialBalanceDetail(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @Parameter(description = "Param File") @RequestPart(value = "file", required = false) MultipartFile file,
            @Parameter(description = "Param Json Data") @RequestPart(value = "jsonData") String jsonData,
            @Parameter(description = "Múi giờ của người dùng, vd Asia/Bangkok") @RequestHeader(value = "tz", required = false) String tz
    ) {
        try {
            return apService.exportDataAgedTrialBalanceDetail(cid, uid, file, jsonData, DateTimeUtils.resolveZone(tz));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("list-ap-vendor/export-data")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_AP - List By Vendor - Export Data",
            description = "ERP_AP - List By Vendor - Export Data",
            tags = {"ApTransHeaderAPI"}
    )
    @Parameter(
            in = ParameterIn.HEADER,
            description = "Addition Key to bypass authen",
            name = "key",
            schema = @Schema(implementation = String.class)
    )
    ResponseEntity<?> exportDataVendors(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @Parameter(description = "Param File") @RequestPart(value = "file", required = false) MultipartFile file,
            @Parameter(description = "Param Json Data") @RequestPart(value = "jsonData") String jsonData,
            @Parameter(description = "Param Search") @RequestParam(value = "search", defaultValue = "#", required = false) String search,
            @Parameter(description = "Pageable") Pageable pageable
    ) {
        try {
            return apService.exportDataVendors(cid, uid, file, jsonData, processSearchString(search.trim()), pageable);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("list-ap-vendor-detail/export-data")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_AP - List By Vendor Detail - Export Data",
            description = "ERP_AP - List By Vendor Detail - Export Data",
            tags = {"ApTransHeaderAPI"}
    )
    @Parameter(
            in = ParameterIn.HEADER,
            description = "Addition Key to bypass authen",
            name = "key",
            schema = @Schema(implementation = String.class)
    )
    ResponseEntity<?> exportDataVendorDetail(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @Parameter(description = "Param File") @RequestPart(value = "file", required = false) MultipartFile file,
            @Parameter(description = "Param Json Data") @RequestPart(value = "jsonData") String jsonData,
            @Parameter(description = "Param Search") @RequestParam(value = "search", defaultValue = "#", required = false) String search,
            @Parameter(description = "Pageable") Pageable pageable
    ) {
        try {
            return apService.exportDataVendorDetail(cid, uid, file, jsonData, processSearchString(search.trim()), pageable);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("list-ap-document/export-data")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_AP - List By Document - Export Data",
            description = "ERP_AP - List By Document - Export Data",
            tags = {"ApTransHeaderAPI"}
    )
    @Parameter(
            in = ParameterIn.HEADER,
            description = "Addition Key to bypass authen",
            name = "key",
            schema = @Schema(implementation = String.class)
    )
    ResponseEntity<?> exportDataDocument(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @Parameter(description = "Param File") @RequestPart(value = "file", required = false) MultipartFile file,
            @Parameter(description = "Param Json Data") @RequestPart(value = "jsonData") String jsonData,
            @Parameter(description = "Pageable") Pageable pageable
    ) {
        try {
            return apService.exportDataDocument(cid, uid, file, jsonData, pageable);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("print-data/{id}")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_AP - Print Data",
            description = "ERP_AP - Print Data",
            tags = {"ArTransHeaderAPI"}
    )
    @Parameter(
            in = ParameterIn.HEADER,
            description = "Addition Key to bypass authen",
            name = "key",
            schema = @Schema(implementation = String.class)
    )
    ResponseEntity<?> printData(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @Parameter(description = "Path Variable ID") @PathVariable(value = "id") Long id
    ) {
        try {
            return ResponseUtils.handlerSuccess(printService.printData(cid, uid, id, "AP"));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("print-trans/{id}")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_AR - Print Trans",
            description = "ERP_AR - Print Trans",
            tags = {"ArTransHeaderAPI"}
    )
    @Parameter(
            in = ParameterIn.HEADER,
            description = "Addition Key to bypass authen",
            name = "key",
            schema = @Schema(implementation = String.class)
    )
    ResponseEntity<?> printTrans(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @Parameter(description = "Path Variable ID") @PathVariable(value = "id") Long id
    ) {
        try {
            return ResponseUtils.handlerSuccess(printService.printTrans(cid, uid, id, "AP"));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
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
                                         @RequestParam(value = "include",defaultValue = "") Set<String> include) {
        try {
            return ResponseUtils.handlerSuccess(this.service.sendRequest(cid, id, uid, state, include, locale));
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
            , @RequestBody List<CreateApTransHeader> dto) {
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
            , tags = {"ApTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity importAp(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody List<CreateApTransHeader> dto) {
        try {
            return ResponseUtils.handlerSuccess(service.importAp(cid, uid, dto));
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

}

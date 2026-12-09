package com.xdp.erp.accounting.new_feature.api;

import com.xdp.erp.accounting.new_feature.dto.TreasuryPaymentDTO;
import com.xdp.erp.accounting.new_feature.dto.request.CreateApTransHeaderPayment;
import com.xdp.erp.accounting.new_feature.dto.request.CreateArTransHeaderPayment;
import com.xdp.erp.accounting.new_feature.dto.request.CreateGlTransHeaderPayment;
import com.xdp.erp.accounting.new_feature.dto.request.CreateTreasuryHeaderPayment;
import com.xdp.erp.accounting.new_feature.model.TreasuryPayment;
import com.xdp.erp.accounting.new_feature.service.AdvanceRequestAccountingService;
import com.xdp.erp.accounting.new_feature.service.TreasuryPaymentCancelService;
import com.xdp.erp.accounting.new_feature.service.TreasuryPaymentService;
import com.xdp.erp.accounting.request.CancelMultiTransHeaderRequest;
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
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.xdp.erp.accounting.utils.SqlUtil.processSearchString;

@RestController
@RequestMapping("/treasury-payment")
@RequiredArgsConstructor
@Tag(name = "Treasury Payment", description = "Treasury Payment Api")
public class TreasuryPaymentApi {
    private final TreasuryPaymentService treasuryPaymentService;
    private final TreasuryPaymentCancelService treasuryPaymentCancelService;
    private final AdvanceRequestAccountingService advanceRequestAccountingService;

    @PostMapping("/from-advance-request")
    @Operation(summary = "Sinh chứng từ dòng tiền nháp từ đề nghị tạm ứng / hoàn ứng nội bộ eoffice đã duyệt",
            description = "Body: { rootId }. Chuyển khoản -> Giấy báo nợ / có, tiền mặt -> Phiếu chi / thu. "
                    + "Tạm ứng (ADVANCE_INTERNAL): AP Thanh toán cho NCC của nhân viên (vendor.employeeId), cấu hình MD mã ADVANCE_INTERNAL. "
                    + "Hoàn ứng (RETURN_INTERNAL): tạm ứng - đã dùng < 0 -> AP Thanh toán phần chi thêm; > 0 -> AR Thu tiền khách hàng "
                    + "(khách hàng có customer.employeeId của nhân viên); cấu hình MD mã RETURN_INTERNAL, tách theo đối tượng chức năng.")
    public ResponseEntity<?> createFromAdvanceRequest(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @RequestBody Map<String, Object> body
    ) {
        try {
            Object id = body == null ? null : body.get("rootId");
            Long advanceRequestId = id == null || id.toString().isBlank() ? null : Long.valueOf(id.toString().trim());
            return ResponseUtils.handlerSuccess(advanceRequestAccountingService.createFromAdvanceRequest(cid, uid, advanceRequestId));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/create")
    public ResponseEntity<?> create(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @RequestBody TreasuryPaymentDTO paymentDTO
    ) {
        try {
            TreasuryPaymentDTO result = treasuryPaymentService.create(cid, uid, paymentDTO);
            return ResponseUtils.handlerSuccess(result);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PutMapping("/update")
    public ResponseEntity<?> update(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @RequestBody TreasuryPaymentDTO headerDTO
    ) {
        try {
            TreasuryPaymentDTO result = treasuryPaymentService.update(cid, uid, headerDTO);
            return ResponseUtils.handlerSuccess(result);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/check-cancel")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Kiểm tra phiếu thu/chi/giấy báo có đủ điều kiện hủy hay không")
    public ResponseEntity<?> checkCancel(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @RequestParam(value = "id") Long id
    ) {
        try {
            return ResponseUtils.handlerSuccess(treasuryPaymentCancelService.checkCancel(cid, id));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/cancelable-documents")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Danh sách phiếu thu/chi/giấy báo có thể hủy hàng loạt")
    public ResponseEntity<?> listCancelableDocuments(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @RequestParam(value = "treasuryType", defaultValue = "-1") Integer treasuryType,
            @RequestParam(value = "startDate", required = false) String startDate,
            @RequestParam(value = "endDate", required = false) String endDate,
            Pageable pageable
    ) {
        try {
            Instant fromDateInstant = DateTimeUtils.convertStringToInstant(startDate);
            Instant toDateInstant = DateTimeUtils.convertStringToInstant(endDate);
            return ResponseUtils.handlerSuccess(treasuryPaymentCancelService.listCancelableDocuments(
                    cid,
                    treasuryType,
                    DateTimeUtils.normalizeFromDate(fromDateInstant),
                    DateTimeUtils.normalizeToDateExclusive(toDateInstant),
                    pageable));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/cancel-multi")
    @ActionMapping(action = Permission.CANCEL)
    @Operation(summary = "Hủy hàng loạt phiếu thu/chi/giấy báo")
    public ResponseEntity<?> cancelMulti(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @RequestBody CancelMultiTransHeaderRequest request
    ) {
        try {
            return ResponseUtils.handlerSuccess(treasuryPaymentCancelService.cancelMulti(cid, uid, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @DeleteMapping("/{id}")
    @ActionMapping(action = Permission.DELETE)
    @Operation(summary = "Soft delete Treasury Payment by Id", description = "Soft delete Treasury Payment, path param is id")
    public ResponseEntity<?> delete(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @Parameter(description = "Path Variable") @PathVariable(value = "id") Long id
    ) {
        try {
            return ResponseUtils.handlerSuccess(treasuryPaymentService.delete(cid, uid, id));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/detail/{id}")
    public ResponseEntity<?> getDetail(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @PathVariable("id") Long id
    ) {
        try {
            TreasuryPaymentDTO result = treasuryPaymentService.getDetail(id);
            return ResponseUtils.handlerSuccess(result);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/search")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Search all Transaction with type"
            , description = "Search all Transaction "
            , tags = {"ArTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity<?> search(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid

            , @RequestParam(value = "search", defaultValue = "#") String search
            , @RequestParam(value = "transactionTypeIds", defaultValue = "0") String transactionTypeIds
            , @RequestParam(value = "currencyIds", defaultValue = "0") String currencyIds
            , @RequestParam(value = "statusWork", defaultValue = "-1") Integer statusWork
            , @Parameter(description = "Danh sách typeCreate, cách nhau dấu phẩy (-1 = tất cả)") @RequestParam(value = "typeCreate", defaultValue = "-1") String typeCreate
            , @Parameter(description = "treasuryType (-1 = tất cả)") @RequestParam(value = "treasuryType", defaultValue = "-1") Integer treasuryType
            , @Parameter(description = "Trạng thái bản ghi (1 = hoạt động, 0 = đã xóa, -1 = tất cả)") @RequestParam(value = "status", defaultValue = "1") Integer status
            , Pageable pageable) {
        try {
            Page<Map<String, Object>> results = treasuryPaymentService.search(
                    cid, uid, processSearchString(search.trim()), transactionTypeIds, currencyIds, statusWork, typeCreate, treasuryType, status, pageable);
            return ResponseUtils.handlerSuccess(results);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/search-page")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Search all Transaction with type"
            , description = "Search all Transaction "
            , tags = {"ArTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity<?> searchPage(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid

            , @RequestParam(value = "search", defaultValue = "#") String search
            , @RequestParam(value = "transactionTypeIds", defaultValue = "0") String transactionTypeIds
            , @RequestParam(value = "currencyIds", defaultValue = "0") String currencyIds
            , @Parameter(description = "Trạng thái bản ghi (1 = hoạt động, 0 = đã xóa, -1 = tất cả)") @RequestParam(value = "status", defaultValue = "1") Integer status
            , Pageable pageable) {
        try {
            Page<Map<String, Object>> results = treasuryPaymentService.searchPage(
                    cid, uid, processSearchString(search.trim()), transactionTypeIds, currencyIds, status, pageable);
            return ResponseUtils.handlerSuccess(results);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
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
                                         @RequestBody TreasuryPaymentDTO req) {
        try {
            req.setLocale(locale);
            return ResponseUtils.handlerSuccess(this.treasuryPaymentService.sendRequest(cid, id, uid, state, req, include));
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
            treasuryPaymentService.finishRequest(cid,uid,data,state);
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
//            Long formId = treasuryPaymentService.getByProcessInstance(cid, uid, id);
//            return ResponseUtils.handlerSuccess(formId);
//        } catch (Exception ex) {
//            return ResponseUtils.handlerException(ex);
//        }
//    }

    @GetMapping("/count-task")
    protected ResponseEntity<?> countTask(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid
    ) {
        try {
            return ResponseUtils.handlerSuccess(treasuryPaymentService.countTask(RequestContext.of(cid, uid)));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/import-ap")
    @ActionMapping(action = Permission.CREATE)
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity importAp(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody List<CreateApTransHeaderPayment> dto) {
        try {
            return ResponseUtils.handlerSuccess(treasuryPaymentService.importPaymentAp(cid, uid, dto));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/validate-import-ap")
    @ActionMapping(action = Permission.CREATE)
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity validateImportAP(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody List<CreateApTransHeaderPayment> dto) {
        try {
            return ResponseUtils.handlerSuccess(treasuryPaymentService.validateImportPaymentAP(cid, uid, dto));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/import-ar")
    @ActionMapping(action = Permission.CREATE)
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity importAr(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody List<CreateArTransHeaderPayment> dto) {
        try {
            return ResponseUtils.handlerSuccess(treasuryPaymentService.importPaymentAr(cid, uid, dto));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/validate-import-ar")
    @ActionMapping(action = Permission.CREATE)
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity validateImportAR(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody List<CreateArTransHeaderPayment> dto) {
        try {
            return ResponseUtils.handlerSuccess(treasuryPaymentService.validateImportPaymentAR(cid, uid, dto));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/import-gl")
    @ActionMapping(action = Permission.CREATE)
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity importGl(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody List<CreateGlTransHeaderPayment> dto) {
        try {
            return ResponseUtils.handlerSuccess(treasuryPaymentService.importPaymentGl(cid, uid, dto));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/validate-import-gl")
    @ActionMapping(action = Permission.CREATE)
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity validateImportGL(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody List<CreateGlTransHeaderPayment> dto) {
        try {
            return ResponseUtils.handlerSuccess(treasuryPaymentService.validateImportPaymentGL(cid, uid, dto));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/import-borrow")
    @ActionMapping(action = Permission.CREATE)
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity importBorrow(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody List<CreateTreasuryHeaderPayment> dto) {
        try {
            return ResponseUtils.handlerSuccess(treasuryPaymentService.importPaymentBorrow(cid, uid, dto));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/validate-import-borrow")
    @ActionMapping(action = Permission.CREATE)
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity validateImportBorrow(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody List<CreateTreasuryHeaderPayment> dto) {
        try {
            return ResponseUtils.handlerSuccess(treasuryPaymentService.validateImportPaymentBorrow(cid, uid, dto));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }
}

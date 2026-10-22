package com.xdp.erp.accounting.api;

import com.xdp.erp.accounting.dto.ArTransHeaderDTO;
import com.xdp.erp.accounting.request.ApListByTypeRequest;
import com.xdp.erp.accounting.request.ArTransHeaderFilterReq;
import com.xdp.erp.accounting.request.CancelMultiTransHeaderRequest;
import com.xdp.erp.accounting.request.CreateArTransHeader;
import com.xdp.erp.accounting.request.CreateArTransHeaderDTO;
import com.xdp.erp.accounting.request.oldMd.ApproveRequest;
import com.xdp.erp.accounting.service.ArTransHeaderService;
import com.xdp.erp.accounting.service.CreateMultiArTransHeaderWfDTO;
import com.xdp.erp.accounting.service.export.ARTransHeaderService;
import com.xdp.erp.accounting.service.print.TransHeaderPrintService;
import com.xdp.erp.accounting.share.dto.ArTransHeaderShareDto;
import com.xdp.erp.accounting.share.dto.DeleteDTO;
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
import org.apache.commons.lang3.StringUtils;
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

import com.xdp.erp.accounting.utils.DateTimeUtils;
import static com.xdp.erp.accounting.utils.DateTimeUtils.normalizeFromDate;
import static com.xdp.erp.accounting.utils.DateTimeUtils.normalizeToDateExclusive;
import static com.xdp.erp.accounting.utils.SqlUtil.processSearchString;
@RestController
@RequestMapping("ar-trans-header")
@RequiredArgsConstructor
@Tag(name = "Ar Trans Header", description = "Ar Trans Header ")
public class ArTransHeaderApi {
    private final ArTransHeaderService service;
    private final ARTransHeaderService arService;
    private final TransHeaderPrintService printService;

    @GetMapping("/search")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Search all Transaction with type"
            , description = "Search all Transaction "
            , tags = {"ArTransHeader"}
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
            , Pageable pageable) {
        try {
            Instant fromDateInstant = DateTimeUtils.convertStringToInstant(fromDate);
            Instant toDateInstant = DateTimeUtils.convertStringToInstant(toDate);
            Page<Map<String, Object>> results = service.search(
                    cid, uid, processSearchString(search.trim()), transactionTypeIds, fromCurrencyIds, transactionStages,
                    normalizeFromDate(fromDateInstant), normalizeToDateExclusive(toDateInstant), pageable);
            return ResponseUtils.handlerSuccess(results);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/list")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Search all Transaction with type"
            , description = "Search all Transaction "
            , tags = {"ArTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity list(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @Parameter(description = "CustomerId") @RequestParam(value = "customerId", defaultValue = "0") Long customerId) {
        try {
            List<Map<String, Object>> results = service.list(cid, uid, customerId);
            return ResponseUtils.handlerSuccess(results);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }


    @PostMapping("/list-by-customer-and-date-range")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Search all Transaction with type"
            , description = "Search all Transaction "
            , tags = {"ArTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity listCustomerInvoiceByCustomerIdsAndDateRange(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody ArTransHeaderFilterReq request) {
        try {
            List<ArTransHeaderDTO> results = service.getListApproveCustomerInvoiceByCustomerIdsAndDateRange(cid, uid, request);
            return ResponseUtils.handlerSuccess(results);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }


    @PostMapping("")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Create ArTransHeader with mutil Items"
            , description = "Create single Transaction"
            , tags = {"ArTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity create(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody CreateArTransHeaderDTO request) {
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
            , tags = {"ArTransHeader"}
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

    @PostMapping("public")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Create ArTransHeader with mutil Items"
            , description = "Create single Transaction"
            , tags = {"ArTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity createPublic(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody CreateArTransHeaderDTO request) {
        try {
            return ResponseUtils.handlerSuccess(service.createPublic(cid, uid, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/check-integration")
    @ActionMapping(action = {Permission.CREATE})
    public ResponseEntity checkIntegration(
            @RequestHeader("uid") String uid,
            @RequestHeader("cid") Long cid,
            @RequestBody CreateArTransHeaderDTO payload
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

    @PostMapping("/create-single-header")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Create ArTransHeader "
            , description = "Create single Transaction"
            , tags = {"ArTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity createSingleHeader(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody ArTransHeaderDTO request) {
        try {
            return ResponseUtils.handlerSuccess(service.createSingleArTransHeader(cid, uid, request, null));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/create-multi")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Create multi ArTransHeader"
            , description = "Create multi ArTransHeader"
            , tags = {"ArTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity createMulti(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody List<CreateArTransHeaderDTO> dto) {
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
            , tags = {"ArTransHeader"}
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
            , tags = {"ArTransHeader"}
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
    @Operation(summary = "List cancelable ArTransHeader"
            , description = "Danh sách chứng từ AR có thể huỷ hàng loạt (cùng điều kiện với cancel-multi), lọc theo ngày hạch toán"
            , tags = {"ArTransHeader"}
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
    @Operation(summary = "Cancel multi ArTransHeader"
            , description = "Tạo chứng từ huỷ nháp (ghi đảo/ghi âm) cho nhiều chứng từ AR, bỏ qua chứng từ lỗi và trả về danh sách thành công/thất bại"
            , tags = {"ArTransHeader"}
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


    @GetMapping("/search/all")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Search all ArTrans with customerId"
            , description = "Search all ArTrans with customerId "
            , tags = {"ArTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity searchAllDocument(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid

            , @RequestParam(value = "search", defaultValue = "#") String search
            , @RequestParam(value = "customerId", defaultValue = "-1") Long customerId
            , @RequestParam(value = "fromDate", required = false) String fromDate
            , @RequestParam(value = "toDate", required = false) String toDate
            , @RequestParam(value = "transStageIds", defaultValue = "0") String transStageIds
            , Pageable pageable) {
        try {
            Instant fromDateInstant = DateTimeUtils.convertStringToInstant(fromDate);
            Instant toDateInstant = DateTimeUtils.convertStringToInstant(toDate);
            return ResponseUtils.handlerSuccess(service.searchAllDocument(
                    cid, uid, customerId,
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
    @Operation(summary = "Search all ArTrans with customerId"
            , description = "Search all ArTrans with customerId "
            , tags = {"ArTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity searchAllDocument(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestParam(value = "statusWork", defaultValue = "-1") Integer statusWork
            , @RequestBody ArTransHeaderFilterReq request
            , Pageable pageable) {
        try {

            return ResponseUtils.handlerSuccess(service.filterDocument(cid, uid, request, statusWork, pageable));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/list-by-type")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "List by customer Id"
            , description = "List by customer Id "
            , tags = {"ArPaymentHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity listByCustomerId(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody ApListByTypeRequest request
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.listByCustomerIdAndType(cid, uid, request.getCustomerIds(), request.getAccountIds(), request.getCurrencyId(),
                    request.getFromDate(), request.getToDate(), request.getKeyword(), request.getMaxAmount()));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }


    @PutMapping("/{id}")
    @ActionMapping(action = Permission.UPDATE)
    @Operation(summary = "Update ArTransHeader by Id "
            , description = "Update single Transaction, path param is TransactionId"
            , tags = {"ArTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity update(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @Parameter(description = "Path Variable") @PathVariable(value = "id") Long id
            , @RequestBody CreateArTransHeaderDTO dto) {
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
            , tags = {"ArTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getById(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @Parameter(description = "Path Variable") @PathVariable(value = "id") Long id) {
        try {
            return ResponseUtils.handlerSuccess(service.findByCompanyIdAndId(cid, uid, id));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @DeleteMapping("{id}")
    @ActionMapping(action = Permission.DELETE)
    @Operation(summary = "Delete Transaction by Id "
            , description = "Delete single Transaction, path param is TransactionId"
            , tags = {"ArTransHeader"}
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
            , tags = {"ArTransHeader"}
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

    @GetMapping("/search-ar-customer")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Search all ArTrans of customer"
            , description = "Search all ArTrans of customer by customerCode or customerId "
            , tags = {"ArTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity searchArCustomer(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestParam(value = "search", defaultValue = "#", required = false) String search
            , @RequestParam(value = "customerIds", required = false) String customerIdStr
            , Pageable pageable) {
        try {
            return ResponseUtils.handlerSuccess(service.searchArCustomer(cid, uid, customerIdStr, processSearchString(search.trim()), pageable));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/list-aged-trial-balance")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "List by Aged Trial Balance Report"
            , description = "List by Aged Trial Balance Report"
            , tags = {"ArTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity listAgedTrialBalance(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @Parameter(description = "accountIds") @RequestParam String accountIds
            , @RequestParam(value = "customerIds", required = false, defaultValue = "0") String customerIds
            , @RequestParam(value = "toDate", required = false) String toDate
            , @Parameter(description = "Trạng thái thanh toán: UNPAID / PAID_LATE, trống = tất cả")
              @RequestParam(value = "paymentStatus", required = false) String paymentStatus
            , @Parameter(description = "Múi giờ của người dùng, vd Asia/Bangkok") @RequestHeader(value = "tz", required = false) String tz
    ) {
        try {
            ZoneId zone = DateTimeUtils.resolveZone(tz);
            Instant toDateInstant = DateTimeUtils.convertStringToInstant(toDate, zone);
            return ResponseUtils.handlerSuccess(service.listAgedTrialBalance(cid, uid, customerIds, accountIds, toDateInstant, zone, paymentStatus));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/sales-invoice-list")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Sales invoice list Report"
            , description = "Sales invoice list Report"
            , tags = {"ArTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity listInvoiceReport(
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
            return ResponseUtils.handlerSuccess(service.listInvoiceReport(cid, uid,
                    normalizeFromDate(fromDateInstant), normalizeToDateExclusive(toDateInstant), normalizeFromDate(fromDateInvoiceInstant), normalizeToDateExclusive(toDateInvoiceInstant)));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/trial-balance-detail")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Trial Balance Detail Report"
            , description = "Trial Balance Detail Report"
            , tags = {"ArTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity trialBalanceDetail(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @Parameter(description = "accountIds") @RequestParam(value = "accountIds", defaultValue = "") String accountIds
            , @Parameter(description = "offsetAccountIds") @RequestParam(value = "offsetAccountIds", required = false, defaultValue = "") String offsetAccountIds
            , @RequestParam(value = "customerIds", required = false, defaultValue = "") String customerIds
            , @RequestParam(value = "customerId", required = false, defaultValue = "0") Long customerId
            , @Parameter(description = "search theo diễn giải hoặc số hoá đơn") @RequestParam(value = "search", required = false, defaultValue = "") String search
            , @RequestParam(value = "fromDate", required = false) String fromDate
            , @RequestParam(value = "toDate", required = false) String toDate
    ) {
        try {
            Instant fromDateInstant = DateTimeUtils.convertStringToInstant(fromDate);
            Instant toDateInstant = DateTimeUtils.convertStringToInstant(toDate);
            return ResponseUtils.handlerSuccess(service.trialBalanceDetailReportV2(
                    cid, uid, customerIds, customerId, accountIds, offsetAccountIds, search,
                    normalizeFromDate(fromDateInstant), normalizeToDateExclusive(toDateInstant)));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/trial-balance-detail-currency")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Trial Balance Detail Report By Currency"
            , description = "Sổ chi tiết công nợ phải thu theo ngoại tệ"
            , tags = {"ArTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity trialBalanceDetailCurrency(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @Parameter(description = "accountIds") @RequestParam(value = "accountIds", defaultValue = "") String accountIds
            , @Parameter(description = "offsetAccountIds") @RequestParam(value = "offsetAccountIds", required = false, defaultValue = "") String offsetAccountIds
            , @RequestParam(value = "customerIds", required = false, defaultValue = "") String customerIds
            , @RequestParam(value = "customerId", required = false, defaultValue = "0") Long customerId
            , @Parameter(description = "Loại tiền (bỏ trống = tất cả, kể cả tiền hạch toán)") @RequestParam(value = "currencyId", required = false) Long currencyId
            , @Parameter(description = "search theo diễn giải hoặc số hoá đơn") @RequestParam(value = "search", required = false, defaultValue = "") String search
            , @RequestParam(value = "fromDate", required = false) String fromDate
            , @RequestParam(value = "toDate", required = false) String toDate
    ) {
        try {
            Instant fromDateInstant = DateTimeUtils.convertStringToInstant(fromDate);
            Instant toDateInstant = DateTimeUtils.convertStringToInstant(toDate);
            return ResponseUtils.handlerSuccess(service.trialBalanceDetailCurrencyReport(
                    cid, uid, customerIds, customerId, accountIds, offsetAccountIds, currencyId, search,
                    normalizeFromDate(fromDateInstant), normalizeToDateExclusive(toDateInstant)));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/accounts-receivable-payments")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Accounts Receivable Payments Report"
            , description = "Accounts Receivable Payments Report"
            , tags = {"ArTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity accountsReceivablePayments(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @Parameter(description = "accountIds") @RequestParam String accountIds
            , @RequestParam(value = "customerIds", required = false, defaultValue = "0") String customerIds
            , @RequestParam(value = "fromDate", required = false) String fromDate
            , @RequestParam(value = "toDate", required = false) String toDate
    ) {
        try {
            Instant fromDateInstant = DateTimeUtils.convertStringToInstant(fromDate);
            Instant toDateInstant = DateTimeUtils.plusDay(DateTimeUtils.convertStringToInstant(toDate), 1);
            return ResponseUtils.handlerSuccess(service.accountsReceivablePaymentsReport(
                    cid, uid, customerIds, accountIds, normalizeFromDate(fromDateInstant), normalizeToDateExclusive(toDateInstant)));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/accounts-receivable-payments-ver2")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Accounts Receivable Payments Report Ver2"
            , description = "Accounts Receivable Payments Report Ver2"
            , tags = {"ArTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity accountsReceivablePaymentsReportVer2(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestParam(value = "customerIds", required = false, defaultValue = "0") String customerIds
            , @RequestParam(value = "customerId", required = false, defaultValue = "0") Long customerId
            , @Parameter(description = "accountIds") @RequestParam String accountIds
            , @Parameter(description = "offsetAccountIds") @RequestParam(value = "offsetAccountIds", required = false, defaultValue = "") String offsetAccountIds
            , @Parameter(description = "search theo documentNumber/description") @RequestParam(value = "search", required = false, defaultValue = "") String search
            , @RequestParam(value = "fromDate", required = false) String fromDate
            , @RequestParam(value = "toDate", required = false) String toDate
    ) {
        try {
            Instant fromDateInstant = DateTimeUtils.convertStringToInstant(fromDate);
            Instant toDateInstant = DateTimeUtils.convertStringToInstant(toDate);
            return ResponseUtils.handlerSuccess(service.accountsReceivablePaymentsReportVer3(
                    cid, uid, customerIds, customerId, accountIds, offsetAccountIds, search, normalizeFromDate(fromDateInstant), normalizeToDateExclusive(toDateInstant)));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/exists-by-sobId")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "exists by Sob"
            , description = "exists by Sob"
            , tags = {"ArTransHeader"}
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


    @PostMapping("/trial-balance-detail/export")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Export Report"
            , description = "Export Report"
            , tags = {"ArTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity ExportReport(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @Parameter(description = "accountIds") @RequestParam String accountIds
            , @Parameter(description = "offsetAccountIds") @RequestParam(value = "offsetAccountIds", required = false, defaultValue = "") String offsetAccountIds
            , @RequestParam(value = "customerIds", required = false, defaultValue = "0") String customerIds
            , @RequestParam(value = "customerId", required = false, defaultValue = "0") Long customerId
            , @RequestParam(value = "fromDate", required = false) String fromDate
            , @RequestParam(value = "toDate", required = false) String toDate
            , @RequestParam(value = "file", required = false) MultipartFile file
            , @RequestParam(value = "type") String type
    ) {
        try {
            Instant fromDateInstant = DateTimeUtils.convertStringToInstant(fromDate);
            Instant toDateInstant = DateTimeUtils.plusDay(DateTimeUtils.convertStringToInstant(toDate), 1);
            return (ResponseEntity) service.exportTrialBalanceDetail(
                    cid, uid, customerIds, customerId, accountIds, offsetAccountIds, normalizeFromDate(fromDateInstant), normalizeToDateExclusive(toDateInstant), file, type);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/accounts-receivable-payments/export")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Trial Balance Detail Report"
            , description = "Trial Balance Detail Report"
            , tags = {"ArTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity exportAccountsReceivablePayments(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @Parameter(description = "accountIds") @RequestParam String accountIds
            , @Parameter(description = "offsetAccountIds") @RequestParam(value = "offsetAccountIds", required = false, defaultValue = "") String offsetAccountIds
            , @Parameter(description = "search theo documentNumber/description") @RequestParam(value = "search", required = false, defaultValue = "") String search
            , @RequestParam(value = "customerIds", required = false, defaultValue = "0") String customerIds
            , @RequestParam(value = "customerId", required = false, defaultValue = "0") Long customerId
            , @RequestParam(value = "fromDate", required = false) String fromDate
            , @RequestParam(value = "toDate", required = false) String toDate
            , @RequestParam(value = "file", required = false) MultipartFile file
            , @RequestParam(value = "type") String type
    ) {
        try {
            Instant fromDateInstant = DateTimeUtils.convertStringToInstant(fromDate);
            Instant toDateInstant = DateTimeUtils.convertStringToInstant(toDate);
            return (ResponseEntity) service.exportAccountsReceivablePayments(
                    cid, uid, customerIds, customerId, accountIds, offsetAccountIds, search,
                    normalizeFromDate(fromDateInstant), normalizeToDateExclusive(toDateInstant), file, type);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }


    @PostMapping("/sales-invoice-list/export")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "export Report"
            , description = "export Report"
            , tags = {"ArTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity exportListInvoiceReport(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestParam(value = "fromDate", required = false) String fromDate
            , @RequestParam(value = "toDate", required = false) String toDate
            , @RequestParam(value = "fromDateInvoice", required = false) Instant fromDateInvoice
            , @RequestParam(value = "toDateInvoice", required = false) Instant toDateInvoice
            , @RequestParam(value = "file", required = false) MultipartFile file
            , @RequestParam(value = "type") String type
    ) {
        try {
            Instant fromDateInstant = DateTimeUtils.convertStringToInstant(fromDate);
            Instant toDateInstant = DateTimeUtils.convertStringToInstant(toDate);
            return (ResponseEntity) service.exportListInvoiceReport(
                    cid, uid, normalizeFromDate(fromDateInstant), normalizeToDateExclusive(toDateInstant), normalizeFromDate(fromDateInvoice), normalizeToDateExclusive(toDateInvoice), file, type);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }


    @PostMapping("/list-aged-trial-balance/export")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "export Report"
            , description = "export Report"
            , tags = {"ArTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity exportListAgedTrialBalance(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestParam(value = "accountIds") String accountIds
            , @RequestParam(value = "customerIds", required = false, defaultValue = "0") String customerIds
            , @RequestParam(value = "toDate", required = false) Instant toDate
            , @RequestParam(value = "file", required = false) MultipartFile file
            , @RequestParam(value = "type") String type
            , @Parameter(description = "Trạng thái thanh toán: UNPAID / PAID_LATE, trống = tất cả")
              @RequestParam(value = "paymentStatus", required = false) String paymentStatus
            , @Parameter(description = "Múi giờ của người dùng, vd Asia/Bangkok") @RequestHeader(value = "tz", required = false) String tz
    ) {
        try {
            return (ResponseEntity) service.exportListAgedTrialBalance(cid, uid, customerIds, accountIds, toDate, file, type,
                    DateTimeUtils.resolveZone(tz), paymentStatus);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }


    @PostMapping("/list-ar-customer/export")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "export Report"
            , description = "export Report"
            , tags = {"ArTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity exportListARCustomer(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestParam(value = "attachment") String attachment
            , @RequestParam(value = "file", required = false) MultipartFile file
            , @RequestParam(value = "type") String type
    ) {
        try {
            return (ResponseEntity) service.exportListARCustomer(cid, uid, attachment, file, type);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }


    @GetMapping("/sales-receivable-item-detail")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Sổ chi tiết công nợ phải thu theo mặt hàng"
            , description = "Báo cáo sổ chi tiết công nợ phải thu theo từng mặt hàng cho SCM-SO"
            , tags = {"ArTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity salesReceivableItemDetail(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @Parameter(description = "accountIds") @RequestParam(value = "accountIds", defaultValue = "") String accountIds
            , @Parameter(description = "offsetAccountIds") @RequestParam(value = "offsetAccountIds", required = false, defaultValue = "") String offsetAccountIds
            , @RequestParam(value = "customerIds", required = false, defaultValue = "") String customerIds
            , @RequestParam(value = "customerId", required = false, defaultValue = "0") Long customerId
            , @Parameter(description = "search theo diễn giải hoặc số hoá đơn") @RequestParam(value = "search", required = false, defaultValue = "") String search
            , @RequestParam(value = "fromDate", required = false) String fromDate
            , @RequestParam(value = "toDate", required = false) String toDate
    ) {
        try {
            Instant fromDateInstant = DateTimeUtils.convertStringToInstant(fromDate);
            Instant toDateInstant = DateTimeUtils.convertStringToInstant(toDate);
            return ResponseUtils.handlerSuccess(service.salesReceivableItemDetailReport(
                    cid, uid, customerIds, customerId, accountIds, offsetAccountIds, search,
                    normalizeFromDate(fromDateInstant), normalizeToDateExclusive(toDateInstant)));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("sales-receivable-item-detail/export-data")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_AR - List By Sales Receivable Item Detail - Export Data",
            description = "ERP_AR - List By Sales Receivable Item Detail - Export Data",
            tags = {"ArTransHeaderAPI"}
    )
    @Parameter(
            in = ParameterIn.HEADER,
            description = "Addition Key to bypass authen",
            name = "key",
            schema = @Schema(implementation = String.class)
    )
    ResponseEntity<?> exportDataSalesReceivableItemDetail(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @Parameter(description = "Param File") @RequestPart(value = "file", required = false) MultipartFile file,
            @Parameter(description = "Param Json Data") @RequestPart(value = "jsonData") String jsonData
    ) {
        try {
            return arService.exportDataSalesReceivableItemDetail(cid, uid, file, jsonData);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("trial-balance-detail/export-data")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_AR - List By Trial Balance Detail - Export Data",
            description = "ERP_AR - List By Trial Balance Detail - Export Data",
            tags = {"ArTransHeaderAPI"}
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
            return arService.exportDataTrialBalanceDetail(cid, uid, file, jsonData);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("trial-balance-detail-currency/export-data")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_AR - Trial Balance Detail By Currency - Export Data",
            description = "Xuất Sổ chi tiết công nợ phải thu theo ngoại tệ (excel/pdf)",
            tags = {"ArTransHeaderAPI"}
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
            return arService.exportDataTrialBalanceDetailCurrency(cid, uid, file, jsonData);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("trial-balance-detail/export-data-grouped")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_AR - List By Trial Balance Detail - Export Data Grouped",
            description = "ERP_AR - List By Trial Balance Detail - Export Data Grouped",
            tags = {"ArTransHeaderAPI"}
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
            return arService.exportDataTrialBalanceGrouped(cid, uid, file, jsonData);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("accounts-payable-payments/export-data")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_AR - List By Account Payable Payment Report - Export Data",
            description = "ERP_AR - List By Account Payable Payment Report - Export Data",
            tags = {"ArTransHeaderAPI"}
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
            return arService.exportDataAccountPayablePaymentReport(cid, uid, file, jsonData);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("accounts-payable-payments/export-data-detail")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_AR - List By Account Payable Payment Report - Export Data Detail",
            description = "ERP_AR - List By Account Payable Payment Report - Export Data Detail",
            tags = {"ArTransHeaderAPI"}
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
            return arService.exportDataAccountPayablePaymentReportDetail(cid, uid, file, jsonData);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("list-invoice-sales/export-data")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_AR - List By Invoice Documents - Export Data",
            description = "ERP_AR - List By Invoice Documents - Export Data",
            tags = {"ArTransHeaderAPI"}
    )
    @Parameter(
            in = ParameterIn.HEADER,
            description = "Addition Key to bypass authen",
            name = "key",
            schema = @Schema(implementation = String.class)
    )
    ResponseEntity<?> exportDataInvoiceSales(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @Parameter(description = "Param File") @RequestPart(value = "file", required = false) MultipartFile file,
            @Parameter(description = "Param Json Data") @RequestPart(value = "jsonData") String jsonData
    ) {
        try {
            return arService.exportDataInvoiceSales(cid, uid, file, jsonData);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("list-invoice-sales/export-data-detail")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_AR - List By Invoice Documents - Export Data Detail",
            description = "ERP_AR - List By Invoice Documents - Export Data Detail",
            tags = {"ArTransHeaderAPI"}
    )
    @Parameter(
            in = ParameterIn.HEADER,
            description = "Addition Key to bypass authen",
            name = "key",
            schema = @Schema(implementation = String.class)
    )
    ResponseEntity<?> exportDataInvoiceSalesDetail(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @Parameter(description = "Param File") @RequestPart(value = "file", required = false) MultipartFile file,
            @Parameter(description = "Param Json Data") @RequestPart(value = "jsonData") String jsonData
    ) {
        try {
            return arService.exportDataInvoiceSalesDetail(cid, uid, file, jsonData);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("list-aged-trial-balance/export-data")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_AR - List By Aged Trial Balance - Export Data",
            description = "ERP_AR - List By Aged Trial Balance - Export Data",
            tags = {"ArTransHeaderAPI"}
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
            return arService.exportDataAgedTrialBalance(cid, uid, file, jsonData, DateTimeUtils.resolveZone(tz));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("list-aged-trial-balance/export-data-detail")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_AR - List By Aged Trial Balance - Export Data Detail",
            description = "ERP_AR - List By Aged Trial Balance - Export Data Detail",
            tags = {"ArTransHeaderAPI"}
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
            return arService.exportDataAgedTrialBalanceDetail(cid, uid, file, jsonData, DateTimeUtils.resolveZone(tz));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("list-ar-customer/export-data")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_AR - List By Customer - Export Data",
            description = "ERP_AR - List By Customer - Export Data",
            tags = {"ArTransHeaderAPI"}
    )
    @Parameter(
            in = ParameterIn.HEADER,
            description = "Addition Key to bypass authen",
            name = "key",
            schema = @Schema(implementation = String.class)
    )
    ResponseEntity<?> exportDataCustomers(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @Parameter(description = "Param File") @RequestPart(value = "file", required = false) MultipartFile file,
            @Parameter(description = "Param Json Data") @RequestPart(value = "jsonData") String jsonData,
            @Parameter(description = "Param Search") @RequestParam(value = "search", defaultValue = "#", required = false) String search,
            @Parameter(description = "Pageable") Pageable pageable
    ) {
        try {
            return arService.exportDataCustomers(cid, uid, file, jsonData, processSearchString(search.trim()), pageable);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("list-ar-customer-detail/export-data")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_AR - List By Customer Detail - Export Data",
            description = "ERP_AR - List By Customer Detail - Export Data",
            tags = {"ArTransHeaderAPI"}
    )
    @Parameter(
            in = ParameterIn.HEADER,
            description = "Addition Key to bypass authen",
            name = "key",
            schema = @Schema(implementation = String.class)
    )
    ResponseEntity<?> exportDataCustomerDetail(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @Parameter(description = "Param File") @RequestPart(value = "file", required = false) MultipartFile file,
            @Parameter(description = "Param Json Data") @RequestPart(value = "jsonData") String jsonData,
            @Parameter(description = "Param Search") @RequestParam(value = "search", defaultValue = "#", required = false) String search,
            @Parameter(description = "Pageable") Pageable pageable
    ) {
        try {
            return arService.exportDataCustomerDetail(cid, uid, file, jsonData, processSearchString(search.trim()), pageable);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("list-ar-document/export-data")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_AR - List By Document - Export Data",
            description = "ERP_AR - List By Document - Export Data",
            tags = {"ArTransHeaderAPI"}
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
            return arService.exportDataDocument(cid, uid, file, jsonData, pageable);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("print-data/{id}")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_AR - Print Data",
            description = "ERP_AR - Print Data",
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
            return ResponseUtils.handlerSuccess(printService.printData(cid, uid, id, "AR"));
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
            return ResponseUtils.handlerSuccess(printService.printTrans(cid, uid, id, "AR"));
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
                                         @RequestBody List<CreateMultiArTransHeaderWfDTO> createMultiArTransHeaderWfDTOS) {
        try {
            return ResponseUtils.handlerSuccess(this.service.sendRequest(cid, uid, createMultiArTransHeaderWfDTOS, locale));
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
            , tags = {"ArTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity validateImport(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody List<CreateArTransHeader> dto) {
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
            , tags = {"ArTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity importAr(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody List<CreateArTransHeader> dto) {
        try {
            return ResponseUtils.handlerSuccess(service.importAr(cid, uid, dto));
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

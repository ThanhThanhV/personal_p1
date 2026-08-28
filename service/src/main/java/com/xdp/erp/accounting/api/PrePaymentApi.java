package com.xdp.erp.accounting.api;

import com.xdp.erp.accounting.request.CreateFaTransHeader;
import com.xdp.erp.accounting.request.PrepaidExpenseAllocationReportRequest;
import com.xdp.erp.accounting.request.prePayment.AllocatePeriodRequest;
import com.xdp.erp.accounting.request.prePayment.PrePaymentRequest;
import com.xdp.erp.accounting.service.PrePaymentService;
import com.xdp.erp.accounting.service.export.GLPrePaymentService;
import com.xdp.erp.accounting.share.dto.CreateGlTransHeader;
import com.xdp.erp.accounting.utils.DateTimeUtils;
import com.xdp.erp.accounting.utils.MapUtils;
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

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

@RestController
@RequestMapping("prepayment")
@RequiredArgsConstructor
@Tag(name = "PrePaymentAPI", description = "Pre Payment API")
public class PrePaymentApi {

    private final PrePaymentService service;
    private final GLPrePaymentService glService;

    @PostMapping(value = "/create",produces = "application/json")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Create PrePayment"
            , description = "Create PrePayment"
            , tags = { "PrePayment" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity createPrePayment(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody PrePaymentRequest request){
        try {
            return ResponseUtils.handlerSuccess(service.createPrepayment(cid, uid, request));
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
            , @RequestBody List<PrePaymentRequest> dto) {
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
    protected ResponseEntity importPre(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody List<PrePaymentRequest> dto) {
        try {
            return ResponseUtils.handlerSuccess(service.importPre(cid, uid, dto));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/sync")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View CoElement by Transaction Item Id"
            , description = "View single CoElement, path param is CoElementId"
            , tags = { "CoElement" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity sync(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid){
        try {
            service.sync(cid, uid);
            return ResponseUtils.handlerSuccess();
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/sync-aloo")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View CoElement by Transaction Item Id"
            , description = "View single CoElement, path param is CoElementId"
            , tags = { "CoElement" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity syncAloo(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid){
        try {
            service.syncAloo(cid, uid);
            return ResponseUtils.handlerSuccess();
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/get-list")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View PrePayment"
            , description = "View PrePayment"
            , tags = { "PrePayment" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getList(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @RequestParam(value = "searchKey", defaultValue = "#") String searchKey,
            @Parameter(description = "Định dạng yyyy/MM/dd") @RequestParam(value = "toDate", required = false) String toDateString,
            @RequestParam(value = "prepaymentTypes", defaultValue = "-1") List<Integer> prepaymentTypes,
            @RequestParam(value = "status", defaultValue = "-1") List<Integer> status,
            Pageable pageable){
        try {
            // toDate là mốc trên (đến hết ngày) — parse String yyyy/MM/dd theo giờ VN, cùng convention với
            // AccountBalanceApi#reportAccountBalance, tránh lỗi bind trực tiếp String -> Instant (yêu cầu ISO-8601 có Z).
            Instant toDate = DateTimeUtils.toEndOfDayInstant(toDateString, "yyyy/MM/dd", ZoneId.of("Asia/Ho_Chi_Minh"));
            return ResponseUtils.handlerSuccess(service.getPrepaymentList(cid, uid, searchKey, toDate, status, prepaymentTypes, pageable));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/get-list-all")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View PrePayment (all, not paged)"
            , description = "View PrePayment (all, not paged)"
            , tags = { "PrePayment" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getListAll(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @RequestParam(value = "searchKey", defaultValue = "#") String searchKey,
            @Parameter(description = "Định dạng yyyy/MM/dd") @RequestParam(value = "toDate", required = false) String toDateString,
            @RequestParam(value = "prepaymentTypes", defaultValue = "-1") List<Integer> prepaymentTypes,
            @RequestParam(value = "status", defaultValue = "-1") List<Integer> status){
        try {
            Instant toDate = DateTimeUtils.toEndOfDayInstant(toDateString, "yyyy/MM/dd", ZoneId.of("Asia/Ho_Chi_Minh"));
            return ResponseUtils.handlerSuccess(service.getPrepaymentListAll(cid, uid, searchKey, toDate, status, prepaymentTypes));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/view-allocate-period")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "View allocate prePayment by period"
            , description = "View allocate prePayment by period"
            , tags = { "PrePayment" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity allocatePeriod(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @RequestBody AllocatePeriodRequest request){
        try {
            return ResponseUtils.handlerSuccess(service.viewAllocationPeriod(cid, uid, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/write-allocate-period")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Write allocate prePayment by period"
            , description = "Write allocate prePayment by period"
            , tags = { "PrePayment" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity writeAllocatePeriod(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @RequestBody AllocatePeriodRequest request){
        try {
            service.writeAllocationPeriod(cid, uid, request);
            return ResponseUtils.handlerSuccess();
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PutMapping("/delete/{prepaymentId}")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Delete allocate prePayment"
            , description = "Delete allocate prePayment"
            , tags = { "PrePayment" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity delete(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @PathVariable(value = "prepaymentId") Long prepaymentId){
        try {
            service.deletePrepayment(cid, uid, prepaymentId);
            return ResponseUtils.handlerSuccess();
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PutMapping("/changeAllowStatus/{prepaymentId}")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Change allow status of prepayment"
            , description = "Change allow status of prepayment"
            , tags = { "PrePayment" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity changeAllowStatus(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @RequestParam(value = "status", defaultValue = "0") Integer status,
            @PathVariable(value = "prepaymentId") Long prepaymentId){
        try {
            service.changeAllowStatus(cid, uid, prepaymentId, status);
            return ResponseUtils.handlerSuccess();
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PutMapping(value = "/update",produces = "application/json")
    @ActionMapping(action = Permission.UPDATE)
    @Operation(summary = "Update PrePayment"
            , description = "Update PrePayment"
            , tags = { "PrePayment" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity updatePrepayment(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody PrePaymentRequest request){
        try {
            return ResponseUtils.handlerSuccess(service.updatePrepayment(cid, uid, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/get-detail/{prepaymentId}")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View Detail PrePayment"
            , description = "View Detail PrePayment"
            , tags = { "PrePayment" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getDetail(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @PathVariable(value = "prepaymentId") Long prepaymentId){
        try {
            return ResponseUtils.handlerSuccess(service.getDetail(cid, uid, prepaymentId));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/exists-by-coaId")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "exists by Coa"
            , description = "exists by Coa"
            , tags = { "Accounting Declaration" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity existsByCoaId(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestParam(value = "coaId") Long coaId){
        try {
            return ResponseUtils.handlerSuccess(service.existsByCoaId(cid, uid, coaId));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/prepaid-allocation-report")
    @ActionMapping(action = Permission.VIEW)
    protected ResponseEntity prepaidExpenseAllocationReport(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody PrepaidExpenseAllocationReportRequest request){
        try {
            return ResponseUtils.handlerSuccess(service.prepaidExpenseAllocationReport(cid, uid, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/prepaid-allocation-report/export")
    @ActionMapping(action = Permission.VIEW)
    protected ResponseEntity exportPrepaidExpenseAllocationReport(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestParam(value = "file", required = false) MultipartFile file
            , @RequestParam(value = "type") String type
            , @RequestParam(value = "attachment") String attachment
){
        try {
            PrepaidExpenseAllocationReportRequest request = MapUtils.convertMapToClass(attachment, PrepaidExpenseAllocationReportRequest.class);

            return (ResponseEntity) service.exportPrepaidExpenseAllocationReport(cid, uid, request,file,type);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

//    @PostMapping("/list/export")
//    @ActionMapping(action = Permission.VIEW)
//    protected ResponseEntity exportListPrepaymen(
//            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
//            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
//            , @RequestParam(value = "file", required = false) MultipartFile file
//            , @RequestParam(value = "type") String type
//            , @RequestParam(value = "attachment") String attachment
//    ){
//        try {
//            return (ResponseEntity) service.exportListPrepaymen(cid, uid, attachment,file,type);
//        } catch (Exception ex) {
//            return ResponseUtils.handlerException(ex);
//        }
//    }

    @PostMapping("prepaid-allocation/export-data")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_GL - List By Prepaid Allocation Report - Export Data",
            description = "ERP_GL - List By Prepaid Allocation Report - Export Data",
            tags = {"PrePaymentAPI"}
    )
    @Parameter(
            in = ParameterIn.HEADER,
            description = "Addition Key to bypass authen",
            name = "key",
            schema = @Schema(implementation = String.class)
    )
    ResponseEntity<?> exportDataReportPrepaidAllocation(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @Parameter(description = "Param File") @RequestPart(value = "file", required = false) MultipartFile file,
            @Parameter(description = "Param Json Data") @RequestPart(value = "jsonData") String jsonData) {
        try {
            return glService.exportDataReportPrepaidAllocation(cid, uid, file, jsonData);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("list/export-data")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_GL - List By Prepaid Allocation - Export Data",
            description = "ERP_GL - List By Prepaid Allocation - Export Data",
            tags = {"PrePaymentAPI"}
    )
    @Parameter(
            in = ParameterIn.HEADER,
            description = "Addition Key to bypass authen",
            name = "key",
            schema = @Schema(implementation = String.class)
    )
    ResponseEntity<?> exportDataPrepaidAllocation(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @Parameter(description = "Param File") @RequestPart(value = "file", required = false) MultipartFile file,
            @Parameter(description = "Param Json Data") @RequestPart(value = "jsonData") String jsonData) {
        try {
            return glService.exportDataPrepaidAllocation(cid, uid, file, jsonData);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

}

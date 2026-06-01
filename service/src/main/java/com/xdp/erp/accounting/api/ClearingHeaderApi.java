package com.xdp.erp.accounting.api;

import com.xdp.erp.accounting.request.CreateClearingHeaderDTO;
import com.xdp.erp.accounting.request.export.APClearingHeaderRequest;
import com.xdp.erp.accounting.request.export.ARClearingHeaderRequest;
import com.xdp.erp.accounting.request.oldMd.ApproveRequest;
import com.xdp.erp.accounting.service.ClearingHeaderService;
import com.xdp.erp.accounting.service.export.APClearingHeaderService;
import com.xdp.erp.accounting.service.export.ARClearingHeaderService;
import com.xdp.erp.accounting.share.dto.DeleteDTO;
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
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

import static com.xdp.erp.accounting.utils.DateTimeUtils.normalizeFromDate;
import static com.xdp.erp.accounting.utils.DateTimeUtils.normalizeToDateExclusive;
import static com.xdp.erp.accounting.utils.SqlUtil.processSearchString;
@RestController
@RequestMapping("clearing-header")
@RequiredArgsConstructor
@Tag(name = "Clearing Header", description = "Ar Trans Header ")
public class ClearingHeaderApi {

    private final ClearingHeaderService service;
    private final ARClearingHeaderService arService;
    private final APClearingHeaderService apService;

    @PostMapping("")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Create ClearingHeader with mutil Items"
            , description = "Create single Clearing Header"
            , tags = { "ClearingHeader" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity create(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody CreateClearingHeaderDTO request) {
        try {
            return ResponseUtils.handlerSuccess(service.create(cid, uid, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }


    @PostMapping("/create-multi")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Create multi ClearingHeader"
            , description = "Create multi ClearingHeader"
            , tags = { "ClearingHeader" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity createMulti(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody List<CreateClearingHeaderDTO> dto) {
        try {
            return ResponseUtils.handlerSuccess(service.createMulti(cid, uid, dto));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/change-stage")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Change Stage ClearingHeader "
            , description = "Change Stage ClearingHeader"
            , tags = { "ClearingHeader" }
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
    @Operation(summary = "Change Stage ClearingHeader "
            , description = "Change Stage ClearingHeader"
            , tags = { "ClearingHeader" }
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

    @GetMapping("{id}")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View Clearing Header by Id "
            , description = "View single Clearing Header, path param is Clearing HeaderId"
            , tags = { "ClearingHeader" }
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

    @GetMapping("/list-by-customer")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "List by customer Id"
            , description = "List by customer Id "
            , tags = { "ClearingHeader" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity listByCustomerId(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestParam(value = "search", defaultValue = "#") String search
            , @Parameter(description = "CustomerId") @RequestParam String customerIds
            , @RequestParam(value = "accountIds", required = false) String accountIds
            , @RequestParam(value = "clearingStatus", defaultValue = "-1") Integer clearingStatus
            , @RequestParam(value = "currencyId", defaultValue = "0") Long currencyId
            , @RequestParam(value = "fromDate", required = false) String fromDate
            , @RequestParam(value = "toDate", required = false) String toDate
            , @RequestParam(value = "recordType", defaultValue = "0") Integer recordType
            , @RequestParam(value = "debitStatus", required = false) Integer debitStatus
    ) {
        try{
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy/MM/dd");

            Instant fromDateInstant = null;
            if (fromDate != null && !fromDate.isBlank()) {
                fromDateInstant = LocalDate.parse(fromDate, formatter)
                        .atStartOfDay(ZoneId.of("Asia/Ho_Chi_Minh"))
                        .toInstant();
            }

            Instant toDateInstant = null;
            if (toDate != null && !toDate.isBlank()) {
                toDateInstant = LocalDate.parse(toDate, formatter)
                        .atStartOfDay(ZoneId.of("Asia/Ho_Chi_Minh"))
                        .toInstant();
            }
            return ResponseUtils.handlerSuccess(service.listByCustomerIdAndType(
                    cid, uid, processSearchString(search), customerIds, accountIds,
                    normalizeFromDate(fromDateInstant), normalizeToDateExclusive(toDateInstant), clearingStatus, currencyId, recordType, debitStatus));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/list-by-vendor")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "List by vendor Id"
            , description = "List by vendor Id "
            , tags = { "ClearingHeader" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity listByVendorId(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestParam(value = "search", defaultValue = "#") String search
            , @Parameter(description = "vendorIds") @RequestParam String vendorIds
            , @RequestParam(value = "accountIds", required = false) String accountIds
            , @RequestParam(value = "clearingStatus", defaultValue = "-1") Integer clearingStatus
            , @RequestParam(value = "currencyId", defaultValue = "0") Long currencyId
            , @RequestParam(value = "fromDate", required = false) String fromDate
            , @RequestParam(value = "toDate", required = false) String toDate
            , @RequestParam(value = "recordType", defaultValue = "0") Integer recordType
            , @RequestParam(value = "debitStatus", required = false) Integer debitStatus
    ) {
        try{
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy/MM/dd");

            Instant fromDateInstant = null;
            if (fromDate != null && !fromDate.isBlank()) {
                fromDateInstant = LocalDate.parse(fromDate, formatter).atStartOfDay(ZoneId.of("Asia/Ho_Chi_Minh")).toInstant();
            }

            Instant toDateInstant = null;
            if (toDate != null && !toDate.isBlank()) {
                toDateInstant = LocalDate.parse(toDate, formatter).plusDays(1).atStartOfDay(ZoneId.of("Asia/Ho_Chi_Minh")).toInstant();
            }
            return ResponseUtils.handlerSuccess(service.listByVendorIdAndType(
                    cid, uid, processSearchString(search), vendorIds, accountIds,
                    normalizeFromDate(fromDateInstant), normalizeToDateExclusive(toDateInstant), clearingStatus, currencyId, recordType, debitStatus));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @DeleteMapping("{id}")
    @ActionMapping(action = Permission.DELETE)
    @Operation(summary = "Delete Clearing Header by Id "
            , description = "Delete Clearing Header, path param is Clearing HeaderId"
            , tags = { "ClearingHeader" }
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

    @DeleteMapping("/delete-multi")
    @ActionMapping(action = Permission.DELETE)
    @Operation(summary = "Delete Clearing Header by Id "
            , description = "Delete single Clearing Header, path param is Clearing HeaderId"
            , tags = { "ClearingHeader" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity deleteById(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody DeleteDTO dto){
        try {
            return ResponseUtils.handlerSuccess(service.deleteMulti(cid, uid, dto));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/search-by-customer")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_AR - List By Customer - Search",
            description = "ERP_AR - List By Customer - Search",
            tags = {"ClearingHeaderAPI"}
    )
    @Parameter(
            in = ParameterIn.HEADER,
            description = "Addition Key to bypass authen",
            name = "key",
            schema = @Schema(implementation = String.class)
    )
    ResponseEntity<?> searchByCustomers(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @Parameter(description = "Payload Request") @RequestBody ARClearingHeaderRequest request
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.searchByCustomers(cid, uid, request));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("list-by-customer/export-data")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_AR - List By Customer - Export Data",
            description = "ERP_AR - List By Customer - Export Data",
            tags = {"ClearingHeaderAPI"}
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
            @Parameter(description = "Param Json Data") @RequestPart(value = "jsonData") String jsonData
    ) {
        try {
            return arService.exportDataCustomers(cid, uid, file, jsonData);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/search-by-vendor")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_AP - List By Vendor - Search",
            description = "ERP_AP - List By Vendor - Search",
            tags = {"ClearingHeaderAPI"}
    )
    @Parameter(
            in = ParameterIn.HEADER,
            description = "Addition Key to bypass authen",
            name = "key",
            schema = @Schema(implementation = String.class)
    )
    ResponseEntity<?> searchByVendors(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @Parameter(description = "Payload Request") @RequestBody APClearingHeaderRequest request
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.searchByVendors(cid, uid, request));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("list-by-vendor/export-data")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_AP - List By Vendor - Export Data",
            description = "ERP_AP - List By Vendor - Export Data",
            tags = {"ClearingHeaderAPI"}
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
            @Parameter(description = "Param Json Data") @RequestPart(value = "jsonData") String jsonData
    ) {
        try {
            return apService.exportDataVendors(cid, uid, file, jsonData);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/search-by-customer/export")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "export data"
            , description = "export data"
            , tags = { "ClearingHeader" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity searchByCustomerExport(
              @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestParam(value = "search", defaultValue = "#") String search
            , @Parameter(description = "customerIds") @RequestParam String customerIds
            , @RequestParam(value = "accountIds", required = false) String accountIds
            , @RequestParam(value = "clearingStatus", defaultValue = "-1") String clearingStatus
            , @RequestParam(value = "currencyIds") String currencyIds
            , @RequestParam(value = "fromDate", required = false) String fromDate
            , @RequestParam(value = "toDate", required = false) String toDate
            , @RequestParam(value = "recordType", defaultValue = "0") String recordType
            , @RequestParam(value = "debitStatus", required = false) String debitStatus
            , @RequestParam(value = "file", required = false) MultipartFile file
            , @RequestParam(value = "type") String type
    ) {
        try{
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy/MM/dd");

            Instant fromDateInstant = null;
            if (fromDate != null && !fromDate.isBlank()) {
                fromDateInstant = LocalDate.parse(fromDate, formatter)
                        .atStartOfDay(ZoneId.of("Asia/Ho_Chi_Minh"))
                        .toInstant();
            }

            Instant toDateInstant = null;
            if (toDate != null && !toDate.isBlank()) {
                toDateInstant = LocalDate.parse(toDate, formatter)
                        .atStartOfDay(ZoneId.of("Asia/Ho_Chi_Minh"))
                        .toInstant();
            }
            return (ResponseEntity) service.searchByCustomerExport(
                    cid, uid, search, customerIds, accountIds, clearingStatus, currencyIds,
                    normalizeFromDate(fromDateInstant), normalizeToDateExclusive(toDateInstant), recordType, debitStatus, file, type);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

}

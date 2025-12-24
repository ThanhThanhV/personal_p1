package com.xdp.erp.accounting.api;

import com.xdp.erp.accounting.dto.ApTransHeaderDTO;
import com.xdp.erp.accounting.dto.ExportTemplateDefaultCellRequest;
import com.xdp.erp.accounting.dto.ExportTemplateDropdownRequest;
import com.xdp.erp.accounting.dto.ExportTemplateRequest;
import com.xdp.erp.accounting.request.ApTransHeaderFilterReq;
import com.xdp.erp.accounting.request.CreateApTransHeaderDTO;
import com.xdp.erp.accounting.request.oldMd.ApproveRequest;
import com.xdp.erp.accounting.service.ApTransHeaderService;
import com.xdp.erp.accounting.service.CreateMultiApTransHeaderWfDTO;
import com.xdp.erp.accounting.service.export.APTransHeaderService;
import com.xdp.erp.accounting.service.print.TransHeaderPrintService;
import com.xdp.erp.md.share.dto.DeleteDTO;
import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.policy.utils.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.ss.util.CellRangeAddressList;
import org.apache.poi.xssf.usermodel.XSSFDataValidation;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.xdp.erp.md.share.utils.SqlUtil.processSearchString;

@RestController
@RequestMapping("ap-trans-header")
@RequiredArgsConstructor
@Tag(name = "Ap Trans Header", description = "Ap Trans Header ")
public class ApTransHeaderApi {
    private final ApTransHeaderService service;
    private final APTransHeaderService apService;
    private final TransHeaderPrintService printService;

    @GetMapping("/search")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Search all Ap Transaction with type"
            , description = "Search all Ap Transaction "
            , tags = {"ApTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity search(
            @Parameter(description = "Id of Company") @RequestHeader Long cid
            , @Parameter(description = "Id of User") @RequestHeader String uid

            , @RequestParam(value = "search", defaultValue = "#") String search
            , @RequestParam(value = "transactionTypeIds", defaultValue = "0") String transactionTypeIds
            , @RequestParam(value = "fromCurrencyIds", defaultValue = "0") String fromCurrencyIds
            , @RequestParam(value = "transactionStages", defaultValue = "0") String transactionStages
            , @RequestParam(value = "fromDate", required = false) Date fromDate
            , @RequestParam(value = "toDate", required = false) Date toDate
            , @RequestParam(value = "vendorId", defaultValue = "0") Long vendorId
            , Pageable pageable) {
        try {
            Page<Map<String, Object>> results = service.search(cid, uid, processSearchString(search.trim()), transactionTypeIds, fromCurrencyIds, transactionStages, fromDate, toDate, vendorId, pageable);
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
            @Parameter(description = "Id of Company") @RequestHeader Long cid
            , @Parameter(description = "Id of User") @RequestHeader String uid

            , @RequestParam(value = "search", defaultValue = "#") String search
            , @RequestParam(value = "vendorId", defaultValue = "-1") Long vendorId
            , @RequestParam(value = "fromDate", required = false) Date fromDate
            , @RequestParam(value = "toDate", required = false) Date toDate
            , @RequestParam(value = "transStageIds", defaultValue = "0") String transStageIds
            , Pageable pageable) {
        try {
            return ResponseUtils.handlerSuccess(service.searchAllDocument(cid, uid, vendorId, fromDate, toDate, processSearchString(search.trim()), transStageIds, pageable));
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
            @Parameter(description = "Id of Company") @RequestHeader Long cid
            , @Parameter(description = "Id of User") @RequestHeader String uid

            , @RequestBody ApTransHeaderFilterReq request
            , Pageable pageable) {
        try {

            return ResponseUtils.handlerSuccess(service.filterDocument(cid, uid, request, pageable));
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
            @Parameter(description = "Id of Company") @RequestHeader Long cid
            , @Parameter(description = "Id of User") @RequestHeader String uid
            , @Parameter(description = "VendorId") @RequestParam(value = "vendorId", defaultValue = "0") Long vendorId) {
        try {
            List<Map<String, Object>> results = service.list(cid, uid, vendorId);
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
            @Parameter(description = "Id of Company") @RequestHeader Long cid
            , @Parameter(description = "Id of User") @RequestHeader String uid
            , @RequestBody CreateApTransHeaderDTO request) {
        try {
            return ResponseUtils.handlerSuccess(service.create(cid, uid, request));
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
            @Parameter(description = "Id of Company") @RequestHeader Long cid
            , @Parameter(description = "Id of User") @RequestHeader String uid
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

    @GetMapping("/get-by-process")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "List of invoice documents Report"
            , description = "List of invoice documents Report"
            , tags = {"ApTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getByProcess(
            @Parameter(description = "Id of Company") @RequestHeader Long cid
            , @Parameter(description = "Id of User") @RequestHeader String uid
            , @RequestParam(value = "processId", required = true) Long processId
    ) {
        try {
            ;
            return ResponseUtils.handlerSuccess(service.getByProcess(cid, uid, processId));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }


    @PostMapping("/process-create")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Create ArTransHeader with mutil Items"
            , description = "Create single Transaction"
            , tags = {"ApTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity ProcessCreate(
            @Parameter(description = "Id of Company") @RequestHeader Long cid
            , @Parameter(description = "Id of User") @RequestHeader String uid
            , @RequestBody Map<String, Object> request) {
        try {
            service.processCreate(cid, uid, request);
            service.checkLogError(request.toString(), "success");
            return ResponseUtils.handlerSuccess();
        } catch (Exception ex) {
            if (request.get("data") != null) {
                service.checkLogError(request.toString(), ex.toString());
            } else {
                service.checkLogError("not data", "not data");
            }
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/sync-approve")
    @ActionMapping(action = Permission.UPDATE)
    @Operation(summary = "Create ArTransHeader with mutil Items"
            , description = "Create single Transaction"
            , tags = {"ApTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity syncApprove(
            @Parameter(description = "Id of Company") @RequestHeader Long cid
            , @Parameter(description = "Id of User") @RequestHeader String uid
            , @RequestBody Map<String, Object> request) {
        try {
            service.syncApprove(cid, uid, request);
            service.checkLogError(request.toString(), "success");
            return ResponseUtils.handlerSuccess();
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/sync-reject")
    @ActionMapping(action = Permission.UPDATE)
    @Operation(summary = "Create ArTransHeader with mutil Items"
            , description = "Create single Transaction"
            , tags = {"ApTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity syncReject(
            @Parameter(description = "Id of Company") @RequestHeader Long cid
            , @Parameter(description = "Id of User") @RequestHeader String uid
            , @RequestBody Map<String, Object> request) {
        try {
            service.syncReject(cid, uid, request);
            service.checkLogError(request.toString(), "success");
            return ResponseUtils.handlerSuccess();
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/sync-waiting")
    @ActionMapping(action = Permission.UPDATE)
    @Operation(summary = "Create ArTransHeader with mutil Items"
            , description = "Create single Transaction"
            , tags = {"ApTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity syncWaiting(
            @Parameter(description = "Id of Company") @RequestHeader Long cid
            , @Parameter(description = "Id of User") @RequestHeader String uid
            , @RequestBody Map<String, Object> request) {
        try {
            service.syncWaiting(cid, uid, request);
            service.checkLogError(request.toString(), "success");
            return ResponseUtils.handlerSuccess();
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/create-single-header")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Create ArTransHeader "
            , description = "Create single Transaction"
            , tags = {"ApTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity createSingleHeader(
            @Parameter(description = "Id of Company") @RequestHeader Long cid
            , @Parameter(description = "Id of User") @RequestHeader String uid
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
            @Parameter(description = "Id of Company") @RequestHeader Long cid
            , @Parameter(description = "Id of User") @RequestHeader String uid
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
            @Parameter(description = "Id of Company") @RequestHeader Long cid
            , @Parameter(description = "Id of User") @RequestHeader String uid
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
            @Parameter(description = "Id of Company") @RequestHeader Long cid
            , @Parameter(description = "Id of User") @RequestHeader String uid
            , @RequestBody List<ApproveRequest> request) {
        try {
            return ResponseUtils.handlerSuccess(service.massChangeStage(cid, uid, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/list-by-type")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "List by vendor Id"
            , description = "List by vendor Id "
            , tags = {"ApTransHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity listByCustomerId(
            @Parameter(description = "Id of Company") @RequestHeader Long cid
            , @Parameter(description = "Id of User") @RequestHeader String uid
            , @Parameter(description = "Vendor Id") @RequestParam String vendorIds
            , @RequestParam(value = "accountIds", required = false) String accountIds
            , @RequestParam(value = "currencyId", defaultValue = "0") Long currencyId
            , @RequestParam(value = "toDate", required = false) Date toDate
    ) {
        try {
            ;
            return ResponseUtils.handlerSuccess(service.listByVendorIdAndType(cid, uid, vendorIds, accountIds, currencyId, toDate));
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
            @Parameter(description = "Id of Company") @RequestHeader Long cid
            , @Parameter(description = "Id of User") @RequestHeader String uid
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
            @Parameter(description = "Id of Company") @RequestHeader Long cid
            , @Parameter(description = "Id of User") @RequestHeader String uid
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
            @Parameter(description = "Id of Company") @RequestHeader Long cid
            , @Parameter(description = "Id of User") @RequestHeader String uid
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
            @Parameter(description = "Id of Company") @RequestHeader Long cid
            , @Parameter(description = "Id of User") @RequestHeader String uid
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
            @Parameter(description = "Id of Company") @RequestHeader Long cid
            , @Parameter(description = "Id of User") @RequestHeader String uid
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
            @Parameter(description = "Id of Company") @RequestHeader Long cid
            , @Parameter(description = "Id of User") @RequestHeader String uid
            , @Parameter(description = "accountIds") @RequestParam String accountIds
            , @RequestParam(value = "vendorIds", required = false, defaultValue = "0") String vendorIds
//            , @RequestParam(value = "fromDate", required = false) Date fromDate
            , @RequestParam(value = "toDate", required = false) Date toDate
    ) {
        try {
            ;
            return ResponseUtils.handlerSuccess(service.listAgedTrialBalance(cid, uid, vendorIds, accountIds, toDate));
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
            @Parameter(description = "Id of Company") @RequestHeader Long cid
            , @Parameter(description = "Id of User") @RequestHeader String uid
            , @RequestParam(value = "fromDate", required = false) Date fromDate
            , @RequestParam(value = "toDate", required = false) Date toDate
    ) {
        try {
            ;
            return ResponseUtils.handlerSuccess(service.listOfInvoiceDocumentsReport(cid, uid, fromDate, toDate));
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
            @Parameter(description = "Id of Company") @RequestHeader Long cid
            , @Parameter(description = "Id of User") @RequestHeader String uid
            , @Parameter(description = "accountIds") @RequestParam String accountIds
            , @RequestParam(value = "vendorIds", required = false, defaultValue = "0") String vendorIds
            , @RequestParam(value = "vendorId", required = false, defaultValue = "0") Long vendorId
            , @RequestParam(value = "fromDate", required = false) Date fromDate
            , @RequestParam(value = "toDate", required = false) Date toDate
    ) {
        try {
            ;
            return ResponseUtils.handlerSuccess(service.trialBalanceReport(cid, uid, vendorIds, vendorId, accountIds, fromDate, toDate));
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
            @Parameter(description = "Id of Company") @RequestHeader Long cid
            , @Parameter(description = "Id of User") @RequestHeader String uid
            , @Parameter(description = "accountIds") @RequestParam String accountIds
            , @RequestParam(value = "vendorIds", required = false, defaultValue = "0") String vendorIds
            , @RequestParam(value = "fromDate", required = false) Date fromDate
            , @RequestParam(value = "toDate", required = false) Date toDate
    ) {
        try {
            ;
            return ResponseUtils.handlerSuccess(service.accountsPayablePaymentsReport(cid, uid, vendorIds, accountIds, fromDate, toDate));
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
            @Parameter(description = "Id of Company") @RequestHeader Long cid
            , @Parameter(description = "Id of User") @RequestHeader String uid
            , @Parameter(description = "accountIds") @RequestParam String accountIds
            , @RequestParam(value = "vendorIds", required = false, defaultValue = "0") String vendorIds
            , @RequestParam(value = "vendorId", required = false, defaultValue = "0") Long vendorId
            , @RequestParam(value = "fromDate", required = false) Date fromDate
            , @RequestParam(value = "toDate", required = false) Date toDate
    ) {
        try {
            ;
            return ResponseUtils.handlerSuccess(service.accountsPayablePaymentsReportVer3(cid, uid, vendorIds, vendorId, accountIds, fromDate, toDate));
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
            @Parameter(description = "Id of Company") @RequestHeader Long cid
            , @Parameter(description = "Id of User") @RequestHeader String uid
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
            @Parameter(description = "Id of Company") @RequestHeader Long cid
            , @Parameter(description = "Id of User") @RequestHeader String uid
            , @RequestBody List<Long> ids
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.accountInTransaction(cid, uid, ids));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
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
            @Parameter(description = "Id of Company") @RequestHeader Long cid,
            @Parameter(description = "Id of User") @RequestHeader String uid,
            @Parameter(description = "Param File") @RequestPart(value = "file", required = false) MultipartFile file,
            @Parameter(description = "Param Json Data") @RequestPart(value = "jsonData") String jsonData
    ) {
        try {
            return apService.exportDataTrialBalanceDetail(cid, uid, file, jsonData);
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
            @Parameter(description = "Id of Company") @RequestHeader Long cid,
            @Parameter(description = "Id of User") @RequestHeader String uid,
            @Parameter(description = "Param File") @RequestPart(value = "file", required = false) MultipartFile file,
            @Parameter(description = "Param Json Data") @RequestPart(value = "jsonData") String jsonData
    ) {
        try {
            return apService.exportDataAccountPayablePaymentReport(cid, uid, file, jsonData);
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
            @Parameter(description = "Id of Company") @RequestHeader Long cid,
            @Parameter(description = "Id of User") @RequestHeader String uid,
            @Parameter(description = "Param File") @RequestPart(value = "file", required = false) MultipartFile file,
            @Parameter(description = "Param Json Data") @RequestPart(value = "jsonData") String jsonData
    ) {
        try {
            return apService.exportDataInvoiceDocuments(cid, uid, file, jsonData);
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
            @Parameter(description = "Id of Company") @RequestHeader Long cid,
            @Parameter(description = "Id of User") @RequestHeader String uid,
            @Parameter(description = "Param File") @RequestPart(value = "file", required = false) MultipartFile file,
            @Parameter(description = "Param Json Data") @RequestPart(value = "jsonData") String jsonData
    ) {
        try {
            return apService.exportDataAgedTrialBalance(cid, uid, file, jsonData);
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
            @Parameter(description = "Id of Company") @RequestHeader Long cid,
            @Parameter(description = "Id of User") @RequestHeader String uid,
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
            @Parameter(description = "Id of Company") @RequestHeader Long cid,
            @Parameter(description = "Id of User") @RequestHeader String uid,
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
            @Parameter(description = "Id of Company") @RequestHeader Long cid,
            @Parameter(description = "Id of User") @RequestHeader String uid,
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
            @Parameter(description = "Id of Company") @RequestHeader Long cid,
            @Parameter(description = "Id of User") @RequestHeader String uid,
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
            @Parameter(description = "Id of Company") @RequestHeader Long cid,
            @Parameter(description = "Id of User") @RequestHeader String uid,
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
            @Parameter(description = "Id of Company") @RequestHeader Long cid,
            @Parameter(description = "Id of User") @RequestHeader String uid,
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
    public ResponseEntity<?> sendRequest(@RequestHeader Long cid,
                                         @RequestHeader String uid,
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
    public ResponseEntity<?> sendRequest(@RequestHeader Long cid,
                                         @RequestHeader String uid,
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
    protected ResponseEntity<?> finishRequest(@RequestHeader Long cid
            , @RequestHeader String uid
            , @RequestParam(value = "state") int state
            , @RequestBody Map<String, Object> data) {
        try {
            service.finishRequest(cid,uid,data,state);
            return ResponseUtils.handlerSuccess();
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/byProcessInstance/{id}")
    @ActionMapping(action = Permission.VIEW)
    protected ResponseEntity<?> get(@RequestHeader Long cid
            , @RequestHeader String uid
            , @PathVariable(value = "id") Long id) {
        try {
            Long formId = service.getByProcessInstance(cid, uid, id);
            return ResponseUtils.handlerSuccess(formId);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/ap-template")
    public ResponseEntity<byte[]> exportTemplate(@RequestBody ExportTemplateRequest req) throws UnsupportedEncodingException {
        byte[] bytes = buildTemplate(req);
        String fileName = "ap_template.xlsx";
        String encoded = URLEncoder.encode(fileName, StandardCharsets.UTF_8)
                .replace("+", "%20");

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + encoded + "\"")
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(bytes);
    }

    private byte[] buildTemplate(ExportTemplateRequest req) {
        try (Workbook wb = new XSSFWorkbook();
             ByteArrayOutputStream bos = new ByteArrayOutputStream()) {

            // ===== 0) Params =====
            String sheetName = (req != null && req.getSheetName() != null && !req.getSheetName().isBlank())
                    ? req.getSheetName()
                    : "AP_Tăng giảm công nợ phải trả";

            int startRow1Based = (req != null && req.getStartRow() != null) ? req.getStartRow() : 3; // header 2 dòng
            int endRow1Based   = (req != null && req.getEndRow() != null) ? req.getEndRow() : 200;

            // vùng nhập liệu 0-based (tối thiểu dòng 3)
            int firstRow = Math.max(3, startRow1Based) - 1;
            int lastRow  = Math.max(firstRow, endRow1Based - 1);

            Sheet sheet = wb.createSheet(sheetName);

            // ===== 1) Column widths theo ap_template.xlsx (A..U = 21 cột) =====
            setColWidth(sheet, 0, 16.5);         // A
            setColWidth(sheet, 1, 20.796875);    // B
            setColWidth(sheet, 2, 15.5);         // C
            setColWidth(sheet, 3, 20.796875);    // D
            setColWidth(sheet, 4, 13.0);         // E
            setColWidth(sheet, 5, 15.5);         // F
            setColWidth(sheet, 6, 26.69921875);  // G
            setColWidth(sheet, 7, 13.0);         // H
            setColWidth(sheet, 8, 13.0);         // I
            setColWidth(sheet, 9, 13.0);         // J
            setColWidth(sheet,10, 13.0);         // K
            setColWidth(sheet,11, 13.0);         // L
            setColWidth(sheet,12, 20.3984375);   // M
            setColWidth(sheet,13, 19.19921875);  // N
            setColWidth(sheet,14, 20.5);         // O
            setColWidth(sheet,15, 20.796875);    // P
            setColWidth(sheet,16, 16.8984375);   // Q
            setColWidth(sheet,17, 15.5);         // R
            setColWidth(sheet,18, 14.3984375);   // S
            setColWidth(sheet,19, 18.8984375);   // T
            setColWidth(sheet,20, 14.09765625);  // U

            // ===== 2) Header 2 dòng + merge =====
            Row r1 = sheet.createRow(0); r1.setHeightInPoints(14.4f);
            Row r2 = sheet.createRow(1); r2.setHeightInPoints(14.4f);

            CellStyle headerStyle = createHeaderStyle(wb);

            // Row 1 (A..U)
            String[] row1 = new String[]{
                    "Loại chứng từ *", "Loại giao dịch *", "Loại tiền *", "Ngày chứng từ *",
                    "Ngày hạch toán *", "Đơn vị nội bộ ", "Mã nhà cung cấp *", "Điều khoản thanh toán",
                    "Ngày tính hạn ", "Tham chiếu", "Diễn giải *", "Mẫu số hóa đơn",
                    "Ký hiệu hóa đơn", "Số hóa đơn", "Bên xuất hóa đơn", "Danh mục thuế VAT",
                    "Giao dịch ", "", "", "", ""
            };

            // Row 2 (A..U) - chỉ Q..U có text
            String[] row2 = new String[]{
                    "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "",
                    "Nợ/Có *", "Tài khoản *", "Thuế VAT", "Số tiền nguyên tệ *", "Diễn giải *"
            };

            writeRowWithStyle(r1, row1, headerStyle);
            writeRowWithStyle(r2, row2, headerStyle);

            // Merge A1:P2 (A..P merge dọc 2 dòng) => col 0..15
            for (int c = 0; c <= 15; c++) sheet.addMergedRegion(new CellRangeAddress(0, 1, c, c));
            // Merge Q1:U1 => col 16..20
            sheet.addMergedRegion(new CellRangeAddress(0, 0, 16, 20));

            // phủ style lên cả vùng header A1:U2
            applyStyleToRange(sheet, 0, 1, 0, 20, headerStyle);

            // ===== 3) Tạo các row nhập liệu =====
            for (int r = 2; r <= lastRow; r++) {
                if (sheet.getRow(r) == null) sheet.createRow(r);
            }

            // ===== 4) Default text theo cột (từ body) =====
            if (req != null && req.getDefaults() != null) {
                for (ExportTemplateDefaultCellRequest d : req.getDefaults()) {
                    if (d == null) continue;
                    // TEMPLATE MỚI: 21 cột => 1..21
                    if (d.getCol() == null || d.getCol() < 1 || d.getCol() > 21) continue;
                    if (d.getValue() == null) continue;

                    int col0 = d.getCol() - 1;
                    fillDefaultText(sheet, firstRow, lastRow, col0, d.getValue(), true);
                }
            }

            // ===== 5) Dropdowns theo cột (từ body) =====
            if (req != null && req.getDropdowns() != null) {
                for (ExportTemplateDropdownRequest d : req.getDropdowns()) {
                    if (d == null) continue;
                    // TEMPLATE MỚI: 21 cột => 1..21
                    if (d.getCol() == null || d.getCol() < 1 || d.getCol() > 21) continue;

                    List<String> values = d.getValues();
                    if (values == null || values.isEmpty()) continue;

                    int col0 = d.getCol() - 1;
                    String rangeName = "LIST_COL_" + d.getCol();

                    addDropdownByHiddenList(wb, sheet, values, firstRow, lastRow, col0, col0, rangeName);
                }
            }

            wb.write(bos);
            return bos.toByteArray();

        } catch (Exception e) {
            throw new RuntimeException("Export failed: " + e.getMessage(), e);
        }
    }

    private void setColWidth(Sheet sheet, int colIndex0Based, double excelWidth) {
        sheet.setColumnWidth(colIndex0Based, (int) Math.round(excelWidth * 256));
    }

    private CellStyle createHeaderStyle(Workbook wb) {
        CellStyle style = wb.createCellStyle();

        style.setAlignment(HorizontalAlignment.CENTER);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        style.setWrapText(true);

        style.setBorderTop(BorderStyle.THIN);
        style.setBorderBottom(BorderStyle.THIN);
        style.setBorderLeft(BorderStyle.THIN);
        style.setBorderRight(BorderStyle.THIN);

        return style;
    }

    private void writeRowWithStyle(Row row, String[] values, CellStyle style) {
        for (int c = 0; c < values.length; c++) {
            Cell cell = row.createCell(c);
            cell.setCellValue(values[c] == null ? "" : values[c]);
            cell.setCellStyle(style);
        }
    }

    private void applyStyleToRange(Sheet sheet, int r1, int r2, int c1, int c2, CellStyle style) {
        for (int r = r1; r <= r2; r++) {
            Row row = sheet.getRow(r);
            if (row == null) row = sheet.createRow(r);
            for (int c = c1; c <= c2; c++) {
                Cell cell = row.getCell(c);
                if (cell == null) cell = row.createCell(c);
                cell.setCellStyle(style);
            }
        }
    }

    private void fillDefaultText(Sheet sheet, int firstRow, int lastRow, int col0, String value, boolean onlyIfBlank) {
        for (int r = firstRow; r <= lastRow; r++) {
            Row row = sheet.getRow(r);
            if (row == null) row = sheet.createRow(r);

            Cell cell = row.getCell(col0);
            if (cell == null) cell = row.createCell(col0, CellType.STRING);

            if (!onlyIfBlank) {
                cell.setCellValue(value);
                continue;
            }

            if (cell.getCellType() == CellType.BLANK) {
                cell.setCellValue(value);
            } else {
                String s = cell.toString();
                if (s == null || s.trim().isEmpty()) cell.setCellValue(value);
            }
        }
    }

    private void addDropdownByHiddenList(
            Workbook wb, Sheet targetSheet, List<String> values,
            int firstRow, int lastRow, int firstCol, int lastCol,
            String rangeName
    ) {
        String hiddenSheetNameBase = rangeName + "_HIDDEN";
        String hiddenSheetName = hiddenSheetNameBase;
        int i = 1;
        while (wb.getSheet(hiddenSheetName) != null) {
            hiddenSheetName = hiddenSheetNameBase + "_" + (i++);
        }

        Sheet hidden = wb.createSheet(hiddenSheetName);
        for (int r = 0; r < values.size(); r++) {
            Row row = hidden.getRow(r);
            if (row == null) row = hidden.createRow(r);
            row.createCell(0).setCellValue(values.get(r));
        }

        String finalRangeName = rangeName;
        i = 1;
        while (wb.getName(finalRangeName) != null) {
            finalRangeName = rangeName + "_" + (i++);
        }

        Name named = wb.createName();
        named.setNameName(finalRangeName);
        named.setRefersToFormula(hiddenSheetName + "!$A$1:$A$" + values.size());

        wb.setSheetHidden(wb.getSheetIndex(hidden), true);

        DataValidationHelper helper = targetSheet.getDataValidationHelper();
        DataValidationConstraint constraint = helper.createFormulaListConstraint(finalRangeName);

        CellRangeAddressList addr = new CellRangeAddressList(firstRow, lastRow, firstCol, lastCol);
        DataValidation dv = helper.createValidation(constraint, addr);

        dv.setSuppressDropDownArrow(true);
        dv.setShowErrorBox(true);

        if (dv instanceof XSSFDataValidation) {
            ((XSSFDataValidation) dv).setShowErrorBox(true);
        }
        targetSheet.addValidationData(dv);
    }

    @PostMapping(value = "/import-ap"
            , consumes = {MediaType.APPLICATION_JSON_VALUE,
            MediaType.MULTIPART_FORM_DATA_VALUE, MediaType.APPLICATION_OCTET_STREAM_VALUE},
            produces = {"application/json"})
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Import transaction from excel",
            description = "Import transaction from excel")
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    public ResponseEntity importTransactionAP(
            @Parameter(description = "Id of Company") @RequestHeader Long cid,
            @Parameter(description = "Id of User") @RequestHeader String uid,
            @RequestPart(value = "file") MultipartFile file) throws IOException {
        System.out.println("handle import ap todo");
        return ResponseUtils.handlerSuccess();
    }

}

package com.xdp.erp.accounting.api;

import com.xdp.erp.accounting.request.oldMd.ApproveRequest;
import com.xdp.erp.accounting.request.oldMd.CreateExRateEvaluate;
import com.xdp.erp.accounting.service.ExRateEvaluateService;
import com.xdp.erp.accounting.service.export.GLExRateEvaluateService;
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
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

import static com.xdp.erp.accounting.utils.DateTimeUtils.normalizeFromDate;
import static com.xdp.erp.accounting.utils.DateTimeUtils.normalizeToDateExclusive;
import static com.xdp.erp.accounting.utils.SqlUtil.processSearchString;
@RestController
@RequestMapping("ex-rate-evaluate")
@RequiredArgsConstructor
@Tag(name = "GLExchangeRateEvaluateAPI", description = "GL Exchange Rate Evaluate API")
public class ExchangeRateEvaluateApi {
    private final ExRateEvaluateService service;
    private final GLExRateEvaluateService glService;

    @PostMapping("")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Create ExchangeRateEvaluate"
            , description = "Create ExchangeRateEvaluate"
            , tags = { "ExchangeRateEvaluate" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity create(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody CreateExRateEvaluate request) {
        try {
            return ResponseUtils.handlerSuccess(service.create(cid, uid, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PutMapping("/{id}")
    @ActionMapping(action = Permission.UPDATE)
    @Operation(summary = "Update ExRateEvaluate by Id "
            , description = "Update ExRateEvaluate by Id"
            , tags = { "ExchangeRateEvaluate" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity update(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @Parameter(description = "Path Variable") @PathVariable(value = "id") Long id
            , @RequestBody CreateExRateEvaluate dto) {
        try {
            return ResponseUtils.handlerSuccess(service.update(cid, uid, id, dto));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("{id}")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View ExchangeRateEvaluate"
            , description = "View ExchangeRateEvaluate"
            , tags = { "ExchangeRateEvaluate" }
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

    @GetMapping("/items/{id}")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View EREItems by Id "
            , description = "View EREItems"
            , tags = { "ExchangeRateEvaluate" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getItemsById(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @Parameter(description = "Path Variable") @PathVariable(value = "id") Long id){
        try {
            return ResponseUtils.handlerSuccess(service.listByExchangeRateEvaluateId(cid, id));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }
    @DeleteMapping("{id}")
    @ActionMapping(action = Permission.DELETE)
    @Operation(summary = "Delete ExchangeRateEvaluate"
            , description = "Delete ExchangeRateEvaluate"
            , tags = { "ExchangeRateEvaluate" }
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

    @GetMapping("/search")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "search ExchangeRateEvaluate"
            , description = "search ExchangeRateEvaluate"
            , tags = { "ExchangeRateEvaluate" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getByReferenceId(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestParam(value = "search", defaultValue = "#") String search
            , @RequestParam(value = "exRateEvaluateStage", required = false) String exRateEvaluateStage
            , @RequestParam(value = "fromDate", required = false) String fromDate
            , @RequestParam(value = "toDate", required = false) String toDate
            , Pageable pageable){
        try {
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
            return ResponseUtils.handlerSuccess(service.search(cid, processSearchString(search), exRateEvaluateStage,
                    normalizeFromDate(fromDateInstant), normalizeToDateExclusive(toDateInstant), pageable));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/change-stage")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Change Stage ExchangeRateEvaluate"
            , description = "Change Stage ExchangeRateEvaluate"
            , tags = { "ExchangeRateEvaluate" }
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
    @Operation(summary = "Change Stage ExchangeRateEvaluate "
            , description = "Change Stage ExchangeRateEvaluate"
            , tags = { "ExchangeRateEvaluate" }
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

    @GetMapping("/posting/{id}")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "View EREPosting by Id "
            , description = "View EREPosting"
            , tags = { "ExchangeRateEvaluate" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getPostingById(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @Parameter(description = "Path Variable") @PathVariable(value = "id") Long id){
        try {
            return ResponseUtils.handlerSuccess(service.listEREPostingById(cid, id));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/exists-by-sobId")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "exists by Sob"
            , description = "exists by Sob"
            , tags = { "ExchangeRateEvaluate" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity existsByCoaId(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestParam(value = "sobId") Long sobId){
        try {
            return ResponseUtils.handlerSuccess(service.existsByCoaId(cid, uid, sobId));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

//    @PostMapping("list/export")
//    @ActionMapping(action = Permission.VIEW)
//    @Operation(summary = "export data "
//            , description = "export data "
//            , tags = { "GL" }
//    )
//    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
//            , schema = @Schema(implementation = String.class))
//    protected ResponseEntity ExportListERE(
//            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
//            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
//            , @RequestParam(value = "attachment") String attachment
//            , @RequestParam(value = "file", required = false) MultipartFile file
//            ,@RequestParam(value = "type") String type
//    ) {
//        try {
//            return (ResponseEntity) service.ExportListERE(cid, uid, attachment,file,type);
//        } catch (Exception ex) {
//            return ResponseUtils.handlerException(ex);
//        }
//    }

    @PostMapping("list/export-data")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_GL - List By Exchange Rate Evaluate - Export Data",
            description = "ERP_GL - List By Exchange Rate Evaluate - Export Data",
            tags = {"GLExchangeRateEvaluateAPI"}
    )
    @Parameter(
            in = ParameterIn.HEADER,
            description = "Addition Key to bypass authen",
            name = "key",
            schema = @Schema(implementation = String.class)
    )
    ResponseEntity<?> exportDataExchangeRateEvaluate(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @Parameter(description = "Param File") @RequestPart(value = "file", required = false) MultipartFile file,
            @Parameter(description = "Param Json Data") @RequestPart(value = "jsonData") String jsonData) {
        try {
            return glService.exportDataExchangeRateEvaluate(cid, uid, file, jsonData);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

}

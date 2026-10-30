package com.xdp.erp.accounting.new_feature.api;

import com.xdp.erp.accounting.new_feature.dto.TreasuryHeaderDTO;
import com.xdp.erp.accounting.new_feature.dto.filter.TreasuryHeaderFilter;
import com.xdp.erp.accounting.new_feature.dto.request.TreasuryPaymentDetailReportRequest;
import com.xdp.erp.accounting.new_feature.dto.response.TreasuryPaymentDetailLineDTO;
import com.xdp.erp.accounting.new_feature.service.TreasuryHeaderService;
import com.xdp.erp.accounting.new_feature.service.TreasuryPrintService;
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

import java.util.List;
import java.util.Map;
import java.util.Set;


@RestController
@RequestMapping("/treasury-header")
@RequiredArgsConstructor
@Tag(name = "Treasury Header", description = "Treasury Header Api")
public class TreasuryHeaderApi {

    private final TreasuryHeaderService treasuryHeaderService;
    private final TreasuryPrintService printService;

    @PostMapping("/create")
    public ResponseEntity<?> create(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @RequestBody TreasuryHeaderDTO headerDTO
    ) {
        try {
            TreasuryHeaderDTO result = treasuryHeaderService.create(cid, uid, headerDTO);
            return ResponseUtils.handlerSuccess(result);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PutMapping("/update")
    public ResponseEntity<?> update(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @RequestBody TreasuryHeaderDTO headerDTO
    ) {
        try {
            TreasuryHeaderDTO result = treasuryHeaderService.update(cid, uid, headerDTO);
            return ResponseUtils.handlerSuccess(result);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @DeleteMapping("{id}")
    @ActionMapping(action = Permission.DELETE)
    public ResponseEntity<?> deleteById(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @Parameter(description = "Path Variable") @PathVariable(value = "id") Long id) {
        try {
            treasuryHeaderService.delete(cid, uid, id);
            return ResponseUtils.handlerSuccess();
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/check-cancel")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Kiểm tra chứng từ có được phép tạo chứng từ hủy hay không"
            , description = "Trả lỗi nếu chứng từ này đã có 1 chứng từ hủy khác đang còn hiệu lực (chưa bị từ chối). " +
            "Mirror GlTransHeaderApi/FaTransHeaderApi /check-cancel."
            , tags = {"TreasuryHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity<?> checkCancel(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestParam(value = "id") Long id) {
        try {
            return ResponseUtils.handlerSuccess(treasuryHeaderService.checkCancel(cid, id));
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
            TreasuryHeaderDTO result = treasuryHeaderService.getDetail(cid, uid, id);
            return ResponseUtils.handlerSuccess(result);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/search")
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
            , @RequestBody TreasuryHeaderFilter filter
            , Pageable pageable) {
        try {
            Page<Map<String, Object>> results = treasuryHeaderService.search(cid, uid, filter, pageable);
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
                                         @RequestBody TreasuryHeaderDTO req) {
        try {
            req.setLocale(locale);
            return ResponseUtils.handlerSuccess(this.treasuryHeaderService.sendRequest(cid, id, uid, state, req, include));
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
            treasuryHeaderService.finishRequest(cid,uid,data,state);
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
//            Long formId = treasuryHeaderService.getByProcessInstance(cid, uid, id);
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
            return ResponseUtils.handlerSuccess(treasuryHeaderService.countTask(RequestContext.of(cid, uid)));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/report/payment-detail")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Báo cáo chi tiết thanh toán vay/tiền gửi"
            , description = "Trả PHẲNG danh sách dòng, sắp xếp theo thứ tự các hồ sơ vay/tiền gửi (mirror sổ chi tiết " +
            "công nợ trial-balance-detail của AR/AP): mỗi hồ sơ gồm 1 dòng Số dư đầu kỳ, các dòng chứng từ phát sinh " +
            "trên TK tiền, 1 dòng Số phát sinh trong kỳ và 1 dòng Số dư cuối kỳ (3 dòng tổng hợp dùng field description " +
            "để chứa mã loại dòng - xem ConstantsAccounting.TRANSACTION_PERIOD)."
            , tags = {"TreasuryHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity<?> paymentDetailReport(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody TreasuryPaymentDetailReportRequest filter
    ) {
        try {
            List<TreasuryPaymentDetailLineDTO> result = treasuryHeaderService.paymentDetailReport(cid, uid, filter);
            return ResponseUtils.handlerSuccess(result);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/report/payment-detail/export")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Xuất excel báo cáo chi tiết thanh toán vay/tiền gửi"
            , tags = {"TreasuryHeader"}
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity<?> exportPaymentDetailReport(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @Parameter(description = "Param File") @RequestPart(value = "file", required = false) MultipartFile file
            , @Parameter(description = "Param Json Data") @RequestPart(value = "jsonData") String jsonData
    ) {
        try {
            return treasuryHeaderService.exportPaymentDetailReport(cid, uid, file, jsonData);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("print-trans/{id}")
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP - Print Trans",
            description = "ERP - Print Trans",
            tags = {"TreasuryHeaderAPI"}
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
            return ResponseUtils.handlerSuccess(printService.print(cid, uid, id, "AP"));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }
}
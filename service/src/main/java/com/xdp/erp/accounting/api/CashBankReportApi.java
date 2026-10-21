package com.xdp.erp.accounting.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.erp.accounting.dto.CashBookDTO;
import com.xdp.erp.accounting.dto.request.CashBankReportFilterReq;
import com.xdp.erp.accounting.service.CashBankTransactionReportService;
import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.policy.utils.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping({"/cash-bank-report"})
@RequiredArgsConstructor
@Tag(name = "Cash & Bank Transaction Report API", description = "Báo cáo giao dịch tiền và ngân hàng từ Quản lý giao dịch tiền và ngân hàng (TreasuryHeader/Details, Không lấy từ GL)")
public class CashBankReportApi {

    private final CashBankTransactionReportService reportService;
    private final ObjectMapper objectMapper;

    @PostMapping(value = {"/search"})
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Tìm kiếm / Lấy dữ liệu Báo cáo giao dịch tiền và ngân hàng (JSON Body)")
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key", schema = @Schema(implementation = String.class))
    public ResponseEntity<?> search(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @RequestBody(required = false) @Valid CashBankReportFilterReq req
    ) {
        try {
            if (req == null) {
                req = new CashBankReportFilterReq();
            }
            List<CashBookDTO> results = reportService.generateReport(cid, uid, req);
            return ResponseUtils.handlerSuccess(results);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping(value = {"/export-excel"}, consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Xuất Excel Báo cáo giao dịch tiền và ngân hàng (Multipart Form-Data)")
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key", schema = @Schema(implementation = String.class))
    public ResponseEntity<?> exportExcelMultipart(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @RequestPart(value = "file", required = false) MultipartFile file,
            @RequestPart(value = "jsonData", required = false) String jsonData
    ) {
        try {
            CashBankReportFilterReq req = null;
            if (StringUtils.hasText(jsonData)) {
                req = objectMapper.readValue(jsonData, CashBankReportFilterReq.class);
            }
            if (req == null) {
                req = new CashBankReportFilterReq();
            }
            return reportService.exportReportExcel(cid, uid, file, req);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

}

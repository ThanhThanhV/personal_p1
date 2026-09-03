package com.xdp.erp.accounting.new_feature.api;

import com.xdp.erp.accounting.new_feature.dto.ForecastingIndicatorDTO;
import com.xdp.erp.accounting.new_feature.service.ForecastingIndicatorService;
import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.policy.utils.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/forecasting-indicator")
@RequiredArgsConstructor
@Tag(name = "Forecasting Indicator", description = "Cấu hình Chỉ tiêu Dự báo Dòng tiền theo Kỳ API")
public class ForecastingIndicatorApi {

    private final ForecastingIndicatorService indicatorService;

    @GetMapping("/by-period/{headerId}")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Lấy danh sách các chỉ tiêu dự báo của 1 Bảng dự báo theo Header ID")
    public ResponseEntity<?> getByHeaderId(
            @RequestHeader(name = "cid") Long cid,
            @PathVariable("headerId") Long headerId) {
        try {
            List<ForecastingIndicatorDTO> result = indicatorService.getByHeaderId(cid, headerId);
            return ResponseUtils.handlerSuccess(result);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PutMapping("/by-period/{headerId}")
    @ActionMapping(action = Permission.UPDATE)
    @Operation(summary = "Cập nhật / Lưu hàng loạt (Bulk Upsert) danh sách chỉ tiêu cho kỳ dự báo")
    public ResponseEntity<?> bulkUpdate(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @PathVariable("headerId") Long headerId,
            @RequestBody ForecastingIndicatorDTO.BulkUpdateReq req) {
        try {
            List<ForecastingIndicatorDTO> result = indicatorService.bulkUpdate(cid, uid, headerId, req);
            return ResponseUtils.handlerSuccess(result);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/copy")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Sao chép cấu hình chỉ tiêu từ kỳ này sang kỳ khác theo Header ID")
    public ResponseEntity<?> copy(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @RequestBody ForecastingIndicatorDTO.CopyReq req) {
        try {
            List<ForecastingIndicatorDTO> result = indicatorService.copy(cid, uid, req);
            return ResponseUtils.handlerSuccess(result);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/by-period/{headerId}/reset")
    @ActionMapping(action = Permission.UPDATE)
    @Operation(summary = "Khôi phục cấu hình chỉ tiêu của kỳ về mặc định từ Danh mục Loại dòng tiền Master Data")
    public ResponseEntity<?> resetToDefault(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @PathVariable("headerId") Long headerId) {

        try {
            List<ForecastingIndicatorDTO> result = indicatorService.resetToDefault(cid, uid, headerId);
            return ResponseUtils.handlerSuccess(result);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/validate-formula")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Kiểm tra tính hợp lệ và cú pháp công thức tính toán chỉ tiêu")
    public ResponseEntity<?> validateFormula(@RequestBody ForecastingIndicatorDTO.ValidateFormulaReq req) {
        try {
            ForecastingIndicatorDTO.ValidateFormulaRes result = indicatorService.validateFormula(req);
            return ResponseUtils.handlerSuccess(result);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }
}

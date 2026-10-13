package com.xdp.erp.accounting.new_feature.api;

import com.xdp.erp.accounting.new_feature.dto.AvailableForecastDocumentDTO;
import com.xdp.erp.accounting.new_feature.dto.CashflowForecastHeaderDTO;
import com.xdp.erp.accounting.new_feature.dto.CashflowForecastItemDTO;
import com.xdp.erp.accounting.new_feature.dto.request.*;
import com.xdp.erp.accounting.new_feature.dto.response.SyncPastCashflowHistoryResponse;
import com.xdp.erp.accounting.new_feature.service.CashflowForecastExportService;
import com.xdp.erp.accounting.new_feature.service.CashflowForecastService;
import com.xdp.erp.accounting.utils.DateTimeUtils;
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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/cashflow-forecast")
@RequiredArgsConstructor
@Tag(name = "Cashflow Forecast", description = "Bảng Dự báo Dòng tiền API")
public class CashflowForecastApi {

    private final CashflowForecastService forecastService;
    private final CashflowForecastExportService exportService;

    @PostMapping("/search")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Tìm kiếm/phân trang danh sách các Bảng dự báo dòng tiền theo kỳ")
    public ResponseEntity<?> search(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @RequestBody(required = false) @Valid CashflowForecastFilterReq filter,
            Pageable pageable) {
        try {
            if (filter != null) {
                filter.setCid(cid);
                filter.setUid(uid);
            } else {
                filter = new CashflowForecastFilterReq();
                filter.setCid(cid);
                filter.setUid(uid);
            }
            Page<CashflowForecastHeaderDTO> results = forecastService.search(filter, pageable);
            return ResponseUtils.handlerSuccess(results);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/{id}")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Xem chi tiết Bảng dự báo dòng tiền theo ID (gồm CashflowForecastHeader + CashflowForecastDetail)")
    public ResponseEntity<?> getById(
            @RequestHeader(name = "cid") Long cid,
            @PathVariable("id") Long id) {
        try {
            CashflowForecastHeaderDTO result = forecastService.getById(cid, id);
            return ResponseUtils.handlerSuccess(result);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/by-period")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Xem chi tiết Bảng dự báo dòng tiền theo Kỳ (forecastPeriod)")
    public ResponseEntity<?> getByPeriod(
            @RequestHeader(name = "cid") Long cid,
            @RequestParam(value = "forecastPeriod", required = false) String forecastPeriod) {
        try {
            CashflowForecastHeaderDTO result = forecastService.getByPeriod(cid, forecastPeriod);
            return ResponseUtils.handlerSuccess(result);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/create")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Khởi tạo Bảng dự báo dòng tiền cho 1 Kỳ")
    public ResponseEntity<?> create(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @RequestBody @Valid CreateCashflowForecastReq req) {
        try {
            CashflowForecastHeaderDTO result = forecastService.create(cid, uid, req);
            return ResponseUtils.handlerSuccess(result);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PutMapping(value = {"/{id}", "/update/{id}"})
    @ActionMapping(action = Permission.UPDATE)
    @Operation(summary = "Cập nhật thông tin Bảng dự báo dòng tiền (diễn giải, số dư tiền đầu kỳ)")
    public ResponseEntity<?> update(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @PathVariable("id") Long id,
            @RequestBody @Valid UpdateCashflowForecastReq req) {
        try {
            CashflowForecastHeaderDTO result = forecastService.update(cid, uid, id, req);
            return ResponseUtils.handlerSuccess(result);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @DeleteMapping(value = {"/{id}", "/delete/{id}"})
    @ActionMapping(action = Permission.DELETE)
    @Operation(summary = "Xóa Bảng dự báo dòng tiền")
    public ResponseEntity<?> delete(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @PathVariable("id") Long id) {
        try {
            forecastService.delete(cid, uid, id);
            return ResponseUtils.handlerSuccess("Xóa Bảng dự báo dòng tiền thành công");
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping(value = {"/{id}/generate", "/generate/{id}"})
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Lấy số dự báo: Tự động quét hóa đơn/PO/SO theo Loại giao dịch gắn với từng Loại dòng tiền và tính toán công thức")
    public ResponseEntity<?> generateForecast(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @PathVariable("id") Long id) {
        try {
            CashflowForecastHeaderDTO result = forecastService.generateForecast(cid, uid, id);
            return ResponseUtils.handlerSuccess(result);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping(value = {"/sync-actual/{id}", "/{id}/sync-actual"})
    @ActionMapping(action = Permission.UPDATE)
    @Operation(summary = "Đồng bộ / Làm mới số thực tế snapshot cho Bảng dự báo dòng tiền")
    public ResponseEntity<?> syncActual(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @PathVariable("id") Long id) {
        try {
            CashflowForecastHeaderDTO result = forecastService.syncActualAmounts(cid, uid, id);
            return ResponseUtils.handlerSuccess(result);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping(value = {"/history/sync-past", "/rebuild-history"})
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Đồng bộ snapshot các kỳ trong quá khứ vào bảng history (từ hóa đơn đầu tiên đến trước fromDate)")
    public ResponseEntity<?> syncPastHistory(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @RequestBody(required = false) SyncPastCashflowHistoryRequest req) {
        try {
            SyncPastCashflowHistoryResponse result = forecastService.syncPastHistory(cid, uid, req);
            return ResponseUtils.handlerSuccess(result);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/{id}/details")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Lấy danh sách chi tiết các chứng từ / hóa đơn đã quét được của Bảng dự báo (Audit Breakdown)")
    public ResponseEntity<?> getDetails(
            @RequestHeader(name = "cid") Long cid,
            @PathVariable("id") Long id,
            @RequestParam(name = "fromDate", required = false) Instant fromDate,
            @RequestParam(name = "toDate", required = false) Instant toDate,
            @RequestParam(name = "cashflowTypeCode", required = false) String cashflowTypeCode) {
        try {
            List<CashflowForecastItemDTO> items = forecastService.getDetails(id, fromDate, toDate, cashflowTypeCode);
            return ResponseUtils.handlerSuccess(items);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping(value = {"/{id}/items", "/items/add"})
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Thêm chứng từ thủ công vào một loại dòng tiền trong bảng dự báo")
    public ResponseEntity<?> addManualItem(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @PathVariable(value = "id", required = false) Long pathId,
            @RequestBody @Valid AddForecastItemReq req) {
        try {
            Long headerId = pathId != null ? pathId : (req != null ? req.getForecastHeaderId() : null);
            CashflowForecastItemDTO result = forecastService.addManualItem(cid, uid, headerId, req);
            return ResponseUtils.handlerSuccess(result);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @RequestMapping(method = {RequestMethod.DELETE, RequestMethod.POST}, value = {"/{id}/items/{itemId}", "/items/delete"})
    @ActionMapping(action = Permission.DELETE)
    @Operation(summary = "Xóa dòng chứng từ dự báo khỏi mảng JSON của loại dòng tiền")
    public ResponseEntity<?> deleteItem(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @PathVariable(value = "id", required = false) Long pathId,
            @RequestParam(value = "id", required = false) Long paramId,
            @RequestParam(value = "cashflowTypeCode", required = false) String cashflowTypeCode,
            @PathVariable(value = "itemId", required = false) Long pathItemId,
            @RequestParam(value = "itemId", required = false) Long paramItemId) {
        try {
            Long headerId = pathId != null ? pathId : paramId;
            Long targetItemId = pathItemId != null ? pathItemId : paramItemId;
            forecastService.deleteItem(cid, uid, headerId, cashflowTypeCode, targetItemId);
            return ResponseUtils.handlerSuccess("Xóa dòng chứng từ dự báo thành công");
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping(value = {"/{id}/available-documents", "/available-documents"})
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Tra cứu danh sách chứng từ từ các nguồn (AR, AP, PO, SO, LOAN...) khả dụng đưa vào dự báo")
    public ResponseEntity<?> getAvailableDocuments(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid", required = false) String uid,
            @PathVariable(value = "id", required = false) Long pathId,
            @RequestParam(value = "id", required = false) Long paramId,
            @RequestParam(name = "source", required = false) String source,
            @RequestParam(name = "cashflowTypeCode", required = false) String cashflowTypeCode,
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "fromDate", required = false) String fromDate,
            @RequestParam(name = "toDate", required = false) String toDate,
            @RequestParam(name = "includeOverdue", required = false, defaultValue = "false") Boolean includeOverdue) {
        try {
            Long headerId = pathId != null ? pathId : paramId;
            Instant fromDateInstant = DateTimeUtils.parseInstant(fromDate);
            Instant toDateInstant = DateTimeUtils.parseInstant(toDate);
            List<AvailableForecastDocumentDTO> results = forecastService.getAvailableDocuments(cid, uid, headerId, source, cashflowTypeCode, keyword, fromDateInstant, toDateInstant, includeOverdue);
            return ResponseUtils.handlerSuccess(results);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping(value = {"/{id}/items/bulk-update", "/items/bulk-update"})
    @ActionMapping(action = Permission.UPDATE)
    @Operation(summary = "Cập nhật hàng loạt chứng từ chi tiết: Thêm nhiều chứng từ, cập nhật trạng thái sử dụng, xóa chứng từ")
    public ResponseEntity<?> bulkUpdateItems(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @PathVariable(value = "id", required = false) Long pathId,
            @RequestBody @Valid BulkUpdateForecastItemsReq req) {
        try {
            Long headerId = pathId != null ? pathId : (req != null ? req.getForecastHeaderId() : null);
            forecastService.bulkUpdateItems(cid, uid, headerId, req);
            return ResponseUtils.handlerSuccess("Cập nhật danh sách chứng từ thành công");
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping(value = {"/export-data", "/export-excel"})
    @ActionMapping(action = Permission.VIEW)
    @Operation(
            summary = "ERP_CASHFLOW_FORECAST - Export Data",
            description = "ERP_CASHFLOW_FORECAST - Export Data",
            tags = {"CashflowForecastAPI"}
    )
    @Parameter(
            in = ParameterIn.HEADER,
            description = "Addition Key to bypass authen",
            name = "key",
            schema = @Schema(implementation = String.class)
    )
    public ResponseEntity<?> exportData(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
            @Parameter(description = "Param File") @RequestPart(value = "file", required = false) MultipartFile file,
            @Parameter(description = "Param Json Data") @RequestPart(value = "jsonData", required = false) String jsonData) {
        try {
            return exportService.exportForecastExcel(cid, uid, file, jsonData);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }
}

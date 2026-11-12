package com.xdp.bidv.api;

import com.xdp.bidv.request.BankTransactionImportRow;
import com.xdp.bidv.service.BankTransactionImportService;
import com.xdp.bidv.service.BankTransactionPoolService;
import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.policy.utils.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import static com.xdp.erp.accounting.utils.SqlUtil.processSearchString;

@RestController
@RequestMapping("/bank-transaction")
@RequiredArgsConstructor
@Tag(name = "Bank Transaction Pool", description = "Giao dịch ngân hàng đổ về, chờ liên kết với treasury_payment")
public class BankTransactionPoolApi {

    private final BankTransactionPoolService poolService;
    private final BankTransactionImportService importService;

    @GetMapping("/search")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Danh sách giao dịch ngân hàng trong pool")
    public ResponseEntity<?> search(
            @RequestHeader(name = "cid") Long cid,
            @RequestParam(value = "search", defaultValue = "#") String search,
            @Parameter(description = "D = báo nợ, C = báo có, bỏ trống = tất cả")
            @RequestParam(value = "dorc", required = false) String dorc,
            @Parameter(description = "-1 = tất cả, 0 = chưa liên kết, 1 = đã liên kết")
            @RequestParam(value = "mapped", defaultValue = "0") Integer mapped,
            Pageable pageable) {
        try {
            return ResponseUtils.handlerSuccess(
                    poolService.search(cid, processSearchString(search.trim()), dorc, mapped, pageable));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/count-by-mapped")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Tổng số giao dịch đã liên kết và chưa liên kết treasury_payment")
    public ResponseEntity<?> countByMapped(
            @RequestHeader(name = "cid") Long cid,
            @RequestParam(value = "search", defaultValue = "#") String search,
            @Parameter(description = "D = báo nợ, C = báo có, bỏ trống = tất cả")
            @RequestParam(value = "dorc", required = false) String dorc) {
        try {
            return ResponseUtils.handlerSuccess(
                    poolService.countByMapped(cid, processSearchString(search.trim()), dorc));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/validate-import")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Kiểm tra file import, trả lại từng dòng kèm lỗi và cờ trùng, không lưu")
    public ResponseEntity<?> validateImport(
            @RequestHeader(name = "cid") Long cid,
            @RequestBody List<BankTransactionImportRow> rows) {
        try {
            return ResponseUtils.handlerSuccess(importService.validate(cid, rows));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/import")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Lưu các dòng hợp lệ, bỏ qua dòng trùng; còn dòng lỗi thì không lưu dòng nào")
    public ResponseEntity<?> importRows(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @RequestBody List<BankTransactionImportRow> rows) {
        try {
            return ResponseUtils.handlerSuccess(importService.importRows(cid, uid, rows));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/detail/{id}")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Chi tiết một giao dịch ngân hàng")
    public ResponseEntity<?> detail(
            @RequestHeader(name = "cid") Long cid,
            @PathVariable("id") Long id) {
        try {
            return ResponseUtils.handlerSuccess(poolService.getDetail(cid, id));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }
}

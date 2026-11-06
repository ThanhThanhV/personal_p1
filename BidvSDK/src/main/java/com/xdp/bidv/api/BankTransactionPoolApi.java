package com.xdp.bidv.api;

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
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import static com.xdp.erp.accounting.utils.SqlUtil.processSearchString;

@RestController
@RequestMapping("/bank-transaction")
@RequiredArgsConstructor
@Tag(name = "Bank Transaction Pool", description = "Giao dịch ngân hàng đổ về, chờ liên kết với treasury_payment")
public class BankTransactionPoolApi {

    private final BankTransactionPoolService poolService;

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

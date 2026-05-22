package com.xdp.erp.accounting.api;

import com.xdp.erp.accounting.dto.LoanItemHeaderDTO;
import com.xdp.erp.accounting.dto.filter.LoanItemHeaderFilter;
import com.xdp.erp.accounting.service.LoanItemService;
import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.policy.utils.Permission;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/loan-item")
@RequiredArgsConstructor
@Tag(name = "Loan Item", description = "Loan Item Api")
public class LoanItemApi {

    private final LoanItemService loanItemService;

    @PostMapping("/create")
    @ActionMapping(action = Permission.CREATE)
    public ResponseEntity<?> create(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @RequestBody LoanItemHeaderDTO headerDTO
    ) {
        try {
            LoanItemHeaderDTO result = loanItemService.create(cid, uid, headerDTO);
            return ResponseUtils.handlerSuccess(result);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/search")
    @ActionMapping(action = Permission.VIEW)
    public ResponseEntity<?> search(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,

            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "code", required = false) String code,
            @RequestParam(value = "contractCode", required = false) String contractCode,
            @RequestParam(value = "productType", required = false) String productType,
            @RequestParam(value = "states", required = false) List<String> states,
            @RequestParam(value = "interestType", required = false) Long interestType,
            @RequestParam(value = "currencyIds", required = false) List<Long> currencyIds,
            @RequestParam(value = "paymentMethod", required = false) Long paymentMethod,
            @RequestParam(value = "startDate", required = false) Instant startDate,
            @RequestParam(value = "endDate", required = false) Instant endDate,
            @RequestParam(value = "description", required = false) String description,
            Pageable pageable) {
        try {
            LoanItemHeaderFilter filter = LoanItemHeaderFilter.builder()
                    .build();

            Page<Map<String, Object>> results = loanItemService.search(filter, pageable);
            return ResponseUtils.handlerSuccess(results);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/detail/{id}")
    public ResponseEntity<?> getDetail(
            @PathVariable("id") Long id
    ) {
        try {
            LoanItemHeaderDTO result = loanItemService.getDetail(id);
            return ResponseUtils.handlerSuccess(result);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }
}

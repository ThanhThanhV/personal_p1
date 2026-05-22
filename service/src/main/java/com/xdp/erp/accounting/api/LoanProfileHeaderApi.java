package com.xdp.erp.accounting.api;

import com.xdp.erp.accounting.dto.LoanProfileHeaderDTO;
import com.xdp.erp.accounting.dto.filter.LoanProfileHeaderFilter;
import com.xdp.erp.accounting.service.LoanProfileHeaderService;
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
@RequestMapping("/loan-profile-header")
@RequiredArgsConstructor
@Tag(name = "Loan Profile Header", description = "Loan Profile Header Api")
public class LoanProfileHeaderApi {

    private final LoanProfileHeaderService loanProfileHeaderService;

    @PostMapping("/create")
    @ActionMapping(action = Permission.CREATE)
    public ResponseEntity<?> create(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @RequestBody LoanProfileHeaderDTO headerDTO
    ) {
        try {
            LoanProfileHeaderDTO result = loanProfileHeaderService.create(cid, uid, headerDTO);
            return ResponseUtils.handlerSuccess(result);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PutMapping("/update")
    public ResponseEntity<?> update(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @RequestBody LoanProfileHeaderDTO headerDTO
    ) {
        try {
            LoanProfileHeaderDTO result = loanProfileHeaderService.update(cid, uid, headerDTO);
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
            LoanProfileHeaderFilter filter = LoanProfileHeaderFilter.builder()
                    .cid(cid)
                    .uid(uid)
                    .search(search)
                    .code(code)
                    .contractCode(contractCode)
                    .productType(productType)
                    .states(states)
                    .interestType(interestType)
                    .currencyIds(currencyIds)
                    .paymentMethod(paymentMethod)
                    .startDate(startDate)
                    .endDate(endDate)
                    .description(description)
                    .build();

            Page<Map<String, Object>> results = loanProfileHeaderService.search(filter, pageable);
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
            LoanProfileHeaderDTO result = loanProfileHeaderService.getDetail(id);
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
            return ResponseUtils.handlerSuccess(loanProfileHeaderService.delete(cid, uid, id));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }
}

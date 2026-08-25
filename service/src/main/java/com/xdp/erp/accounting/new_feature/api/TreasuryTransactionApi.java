package com.xdp.erp.accounting.new_feature.api;

import com.xdp.erp.accounting.new_feature.dto.TreasuryTransactionDTO;
import com.xdp.erp.accounting.new_feature.dto.filter.TreasuryTransactionFilter;
import com.xdp.erp.accounting.new_feature.dto.request.TreasuryTransactionRequest;
import com.xdp.erp.accounting.new_feature.service.TreasuryTransactionService;
import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.policy.utils.Permission;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/treasury-transaction")
@RequiredArgsConstructor
@Tag(name = "Treasury Transaction", description = "Treasury Transaction Api")
public class TreasuryTransactionApi{

    private final TreasuryTransactionService treasuryTransactionService;

    @PostMapping("/search")
    @ActionMapping(action = Permission.VIEW)
    public ResponseEntity<?> search(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @RequestBody TreasuryTransactionFilter filter,
            Pageable pageable) {
        try {
            filter.setCid(cid);
            filter.setUid(uid);
            Page<Map<String, Object>> results = treasuryTransactionService.search(filter, pageable);
            return ResponseUtils.handlerSuccess(results);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/create")
    @ActionMapping(action = Permission.CREATE)
    public ResponseEntity<?> create(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @Valid @RequestBody TreasuryTransactionDTO dto
    ) {
        try {
            TreasuryTransactionDTO result = treasuryTransactionService.create(cid, uid, dto);
            return ResponseUtils.handlerSuccess(result);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/detail/{id}")
    @ActionMapping(action = Permission.VIEW)
    public ResponseEntity<?> getDetail(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @PathVariable("id") Long id) {
        try {
            TreasuryTransactionDTO result = treasuryTransactionService.getDetail(cid, uid, id);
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
            return ResponseUtils.handlerSuccess(treasuryTransactionService.delete(cid, uid, id));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PutMapping("/update")
    @ActionMapping(action = Permission.UPDATE)
    public ResponseEntity<?> update(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @RequestBody TreasuryTransactionDTO headerDTO
    ) {
        try {
            TreasuryTransactionDTO result = treasuryTransactionService.update(cid, uid, headerDTO);
            return ResponseUtils.handlerSuccess(result);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PutMapping("/update-list/{id}")
    @ActionMapping(action = Permission.UPDATE)
    public ResponseEntity<?> updateList(
            @PathVariable Long id,
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @RequestBody List<TreasuryTransactionDTO> headerDTOs
    ) {
        try {
            List<TreasuryTransactionDTO> result = treasuryTransactionService.updateList(cid, uid, headerDTOs, id);
            return ResponseUtils.handlerSuccess(result);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/get-by-profile")
    @ActionMapping(action = Permission.VIEW)
    public ResponseEntity<?> getByProfile(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @RequestBody TreasuryTransactionRequest request
            ) {
        try {
            List<TreasuryTransactionDTO> result = treasuryTransactionService.getByProfileIds(cid, uid, request);
            return ResponseUtils.handlerSuccess(result);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/get-by-payment")
    @ActionMapping(action = Permission.VIEW)
    public ResponseEntity<?> getByPayment(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @RequestBody TreasuryTransactionRequest request
    ) {
        try {
            List<TreasuryTransactionDTO> result = treasuryTransactionService.getByPaymentIds(cid, uid, request);
            return ResponseUtils.handlerSuccess(result);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PutMapping("/send-request/{id}/{state}")
    @ActionMapping(action = Permission.UPDATE)
    public ResponseEntity<?> sendRequest(@RequestHeader(name = "cid") Long cid,
                                         @RequestHeader(name = "uid") String uid,
                                         @RequestHeader(value = "Accept-Language",defaultValue = "") String locale,
                                         @PathVariable("id") Long id,
                                         @PathVariable("state") Integer state,
                                         @RequestParam(value = "include",defaultValue = "") Set<String> include,
                                         @RequestBody TreasuryTransactionDTO req) {
        try {
            req.setLocale(locale);
            return ResponseUtils.handlerSuccess(treasuryTransactionService.sendRequest(cid, id, uid, state, req, include));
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
            treasuryTransactionService.finishRequest(cid,uid,data,state);
            return ResponseUtils.handlerSuccess();
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/count-task")
    protected ResponseEntity<?> countTask(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid
    ) {
        try {
            return ResponseUtils.handlerSuccess(treasuryTransactionService.countTask(RequestContext.of(cid, uid)));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }
}

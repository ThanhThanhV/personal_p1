package com.xdp.erp.accounting.new_feature.api;

import com.xdp.erp.accounting.new_feature.dto.ErpContractDTO;
import com.xdp.erp.accounting.new_feature.service.ErpContractService;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.md.sdk.dto.erp.ErpContractRequestDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("erp/contract")
@RequiredArgsConstructor
public class ErpContractApi {
    private final ErpContractService service;

    @PostMapping("")
    public ResponseEntity<?> create(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @RequestBody ErpContractDTO headerDTO
    ) {
        try {
            ErpContractDTO result = service.create(RequestContext.of(cid, uid), headerDTO);
            return ResponseUtils.handlerSuccess(result);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> update(
            @RequestHeader(name = "cid") Long cid,
            @RequestHeader(name = "uid") String uid,
            @PathVariable(value = "id") Long id,
            @RequestBody ErpContractDTO headerDTO
    ) {
        try {
            ErpContractDTO result = service.update(RequestContext.of(cid, uid), id, headerDTO);
            return ResponseUtils.handlerSuccess(result);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/search")
    public ResponseEntity<?> search(
            @RequestHeader( value =  "cid", defaultValue = "0") Long cid,
            @RequestHeader("uid") String uid,
            @RequestBody ErpContractRequestDTO dto, Pageable pageable
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.search(RequestContext.of(cid, uid), dto, pageable));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/get-list-by-company")
    public ResponseEntity<?> getListByCid(
            @RequestHeader( value =  "cid", defaultValue = "0") Long cid,
            @RequestHeader("uid") String uid,
            @RequestParam(name = "status", defaultValue = "-1") Integer status
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.findByCompanyId(RequestContext.of(cid, uid), status));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/get-previous-list-by-company")
    public ResponseEntity<?> getPreviousListByCid(
            @RequestHeader( value =  "cid", defaultValue = "0") Long cid,
            @RequestHeader("uid") String uid
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.findPreviousContracts(RequestContext.of(cid, uid)));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getById(
            @RequestHeader(value = "cid", defaultValue = "0") Long cid,
            @RequestHeader("uid") String uid,
            @PathVariable("id") Long id
    ){
        try {
            ErpContractDTO result = service.findByCompanyAndId(RequestContext.of(cid, uid), id);
            return ResponseUtils.handlerSuccess(result);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteById(
            @RequestHeader(value = "cid", defaultValue = "0") Long cid,
            @RequestHeader("uid") String uid,
            @PathVariable("id") Long id
    ){
        try {
            service.delete(RequestContext.of(cid, uid), id);
            return ResponseUtils.handlerSuccess();
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }
}

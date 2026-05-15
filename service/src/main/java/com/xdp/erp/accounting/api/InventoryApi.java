package com.xdp.erp.accounting.api;

import com.xdp.erp.accounting.dto.InventoryDTO;
import com.xdp.erp.accounting.dto.InventoryDetailsFilterDTO;
import com.xdp.erp.accounting.dto.InventoryFilterDTO;
import com.xdp.erp.accounting.service.InventoryService;
import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.policy.utils.Permission;
import io.swagger.v3.oas.annotations.Parameter;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;


@RestController
@RequestMapping("inventory")
@RequiredArgsConstructor
public class InventoryApi {
    private final InventoryService inventoryService;

    @PostMapping()
    @ActionMapping(action = Permission.CREATE)
    protected ResponseEntity create(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody InventoryDTO request) {
        try {
            return ResponseUtils.handlerSuccess(inventoryService.create(cid, uid, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/create-hcm")
    @ActionMapping(action = Permission.CREATE)
    protected ResponseEntity createHcm(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody InventoryDTO request) {
        try {
            return ResponseUtils.handlerSuccess(inventoryService.createHcm(cid, uid, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PutMapping()
    @ActionMapping(action = Permission.UPDATE)
    protected ResponseEntity update(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody InventoryDTO request) {
        try {
            return ResponseUtils.handlerSuccess(inventoryService.update(cid, uid, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/filter")
    @ActionMapping(action = Permission.VIEW)
    protected ResponseEntity filterInventory(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody InventoryFilterDTO request
            , Pageable pageable) {
        try {
            return ResponseUtils.handlerSuccess(inventoryService.filterInventory(cid, uid, request, pageable));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

//    @PostMapping("/filter-inventory-details")
//    @ActionMapping(action = Permission.VIEW)
//    protected ResponseEntity filterInventoryDetails(
//            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
//            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
//            , @RequestBody InventoryDetailsFilterDTO request
//            , Pageable pageable) {
//        try {
//            return ResponseUtils.handlerSuccess(inventoryService.filterInventoryDetails(cid, uid, request, pageable));
//        } catch (Exception ex) {
//            return ResponseUtils.handlerException(ex);
//        }
//    }

    @PostMapping("/{id}")
    @ActionMapping(action = Permission.VIEW)
    protected ResponseEntity filterInventoryDetails(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody InventoryDetailsFilterDTO request
            , Pageable pageable
            , @PathVariable(value = "id") Long id) {
        try {
            return ResponseUtils.handlerSuccess(inventoryService.getDetails(cid, uid, id, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/get-all")
    @ActionMapping(action = Permission.VIEW)
    protected ResponseEntity getAll(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
    ) {
        try {
            return ResponseUtils.handlerSuccess(inventoryService.getAll(cid, uid));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @DeleteMapping()
    @ActionMapping(action = Permission.DELETE)
    protected ResponseEntity detele(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestParam(required = true) List<Long> ids
    ) {
        try {
            return ResponseUtils.handlerSuccess(inventoryService.delete(cid, uid, ids));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }
}

package com.xdp.erp.accounting.api;

import com.xdp.erp.accounting.dto.CoProfitPlanDTO;
import com.xdp.erp.accounting.service.CoProfitPlanService;
import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.policy.utils.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AllArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("co-profit-plan")
@AllArgsConstructor
@Tag(name = "CoProfitPlan", description = "CoProfitPlan API ")
public class CoProfitPlanApi {
    private final CoProfitPlanService service;

    @PostMapping("/create")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Create CoProfitPlan"
            , description = "Create CoProfitPlan"
            , tags = {"CoProfitPlan"})
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    public ResponseEntity<?> create(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody CoProfitPlanDTO request) {
        try {
            return ResponseUtils.handlerSuccess(service.create(cid, uid, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PutMapping("/update")
    @ActionMapping(action = Permission.UPDATE)
    @Operation(summary = "Update CoProfitPlan"
            , description = "Update CoProfitPlan"
            , tags = {"CoProfitPlan"})
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    public ResponseEntity<?> update(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody CoProfitPlanDTO request) {
        try {
            return ResponseUtils.handlerSuccess(service.update(cid, uid, request.getId(), request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("/search")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "search CoProfitPlan"
            , description = "search CoProfitPlan"
            , tags = {"CoProfitPlan"})
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    public ResponseEntity search(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestParam(value = "searchKey", required = false, defaultValue = "") String searchKey
            , @RequestBody Map<String, Object> payload,
            Pageable pageable) {
        try {
            return ResponseUtils.handlerSuccess(service.search(cid, uid, payload, pageable));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/get-detail/{id}")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "get detail CoProfitPlan"
            , description = "get detail CoProfitPlan"
            , tags = {"CoProfitPlan"})
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    public ResponseEntity getDetail(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @PathVariable(value = "id") Long id) {
        try {
            return ResponseUtils.handlerSuccess(service.getDetail(cid, uid, id));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @GetMapping("/list")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "List CoProfitPlan"
            , description = "List CoProfitPlan"
            , tags = {"CoProfitPlan"})
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    public ResponseEntity search(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid) {
        try {
            return ResponseUtils.handlerSuccess(service.list(cid));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }
}

package com.xdp.erp.accounting.api;

import com.xdp.erp.accounting.request.report.FixedAssetsReportRequest;
import com.xdp.erp.accounting.service.FixedAssetsReportService;
import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.policy.utils.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("report")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ReportApiV2 {
    final FixedAssetsReportService fixedAssetsReportService;

    @PostMapping("fixed-assets")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Báo cáo tài sản cố định"
            , tags = {"FixedAssetsReport"}
    )
    public ResponseEntity<?> getFixedAssetsReport(@Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid,
                                                  @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid,
                                                  @RequestBody FixedAssetsReportRequest request) {
        try {
            return ResponseUtils.handlerSuccess(fixedAssetsReportService.getFixedAssetsReport(cid, uid, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }
}

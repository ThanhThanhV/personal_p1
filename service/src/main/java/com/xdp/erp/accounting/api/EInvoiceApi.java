package com.xdp.erp.accounting.api;

import com.xdp.erp.accounting.dto.EInvoiceDTO;
import com.xdp.erp.accounting.dto.InvoiceDTO;
import com.xdp.erp.accounting.request.EInvoiceFilter;
import com.xdp.erp.accounting.service.EInvoiceService;
import com.xdp.erp.accounting.service.InvoiceService;
import com.xdp.erp.accounting.utils.bkav_helper.ehoadon.InvoiceDataWS;
import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.policy.utils.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("e-invoice")
@RequiredArgsConstructor
@Tag(name = "E Invoice", description = "E Invoice API ")
public class EInvoiceApi {
    private final EInvoiceService service;

//    @PutMapping("/{id}")
//    @ActionMapping(action = Permission.UPDATE)
//    @Operation(summary = "Update Invoice by Id "
//            , description = "Update single Invoice, path param is InvoiceId"
//            , tags = { "Invoice" }
//    )
//    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
//            , schema = @Schema(implementation = String.class))
//    protected ResponseEntity update(
//            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
//            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
//            , @Parameter(description = "Path Variable") @PathVariable(value = "id") Long id
//            , @RequestBody InvoiceDTO dto) {
//        try {
//            return ResponseUtils.handlerSuccess(service.update(cid, uid, id, dto));
//        } catch (Exception ex) {
//            return ResponseUtils.handlerException(ex);
//        }
//    }

    @PostMapping("create")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Create E Invoice "
            , description = "Create E Invoice"
            , tags = { "E Invoice" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity create(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestParam(value = "commandType") int commandType
            , @RequestBody List<EInvoiceDTO> request) {
        try {
            return ResponseUtils.handlerSuccess(service.createEInvoice(cid, uid, request, commandType));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("replace")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Create E Invoice "
            , description = "Create E Invoice"
            , tags = { "E Invoice" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity replace(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestParam(value = "commandType") int commandType
            , @RequestBody List<EInvoiceDTO> request) {
        try {
            return ResponseUtils.handlerSuccess(service.replaceEInvoice(cid, uid, request, commandType));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("adjust")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Create E Invoice "
            , description = "Create E Invoice"
            , tags = { "E Invoice" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity adjust(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestParam(value = "commandType") int commandType
            , @RequestBody List<EInvoiceDTO> request) {
        try {
            return ResponseUtils.handlerSuccess(service.adjustEInvoice(cid, uid, request, commandType));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PutMapping("update")
    @ActionMapping(action = Permission.CREATE)
    @Operation(summary = "Create E Invoice "
            , description = "Create E Invoice"
            , tags = { "E Invoice" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity update(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestParam(value = "commandType") int commandType
            , @RequestBody List<EInvoiceDTO> request) {
        try {
            return ResponseUtils.handlerSuccess(service.updateEInvoice(cid, uid, request, commandType));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("sign")
    @ActionMapping(action = Permission.SIGNATURE)
    @Operation(summary = "Create E Invoice "
            , description = "Create E Invoice"
            , tags = { "E Invoice" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity sign(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody Map<String, Object> request) {
        try {
            return ResponseUtils.handlerSuccess(service.signEInvoice(cid, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("cancel")
    @ActionMapping(action = Permission.SIGNATURE)
    @Operation(summary = "Create E Invoice "
            , description = "Create E Invoice"
            , tags = { "E Invoice" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity cancel(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody Map<String, Object> request) {
        try {
            return ResponseUtils.handlerSuccess(service.cancelEInvoice(cid, request));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("get-invoice")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Create E Invoice "
            , description = "Create E Invoice"
            , tags = { "E Invoice" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getInvoiceWS(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody EInvoiceDTO payload) {
        try {
            return ResponseUtils.handlerSuccess(service.getInvoiceDataWS(cid, payload));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("get-signed-invoice-by-date-range")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Create E Invoice "
            , description = "Create E Invoice"
            , tags = { "E Invoice" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getInvoiceWSByDateRange(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody Map<String, Object> payload) {
        try {
            return ResponseUtils.handlerSuccess(service.getListSignedInvoiceDataWSByDateRange(cid, payload));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("search")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Create E Invoice "
            , description = "Create E Invoice"
            , tags = { "E Invoice" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity search(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody EInvoiceFilter filter
            , Pageable pageable) {
        try {
            return ResponseUtils.handlerSuccess(service.search(cid, filter, pageable));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("list-with-filter")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Create E Invoice "
            , description = "Create E Invoice"
            , tags = { "E Invoice" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity listWithFilter(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody EInvoiceFilter filter
            ) {
        try {
            return ResponseUtils.handlerSuccess(service.getListWithFilter(cid, filter));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("get-url-pdf")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Get link pdf E Invoice "
            , description = "Get link pdf E Invoice"
            , tags = { "E Invoice" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getLinkPdfUrl(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody Map<String, Object> payload
    ) {
        try {
            return ResponseUtils.handlerSuccess(service.getLinkPdfUrl(cid, payload));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("send-email")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Send Email "
            , description = "Send Email"
            , tags = { "E Invoice" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity sendEmail(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody Map<String, Object> payload) {
        try {
            return ResponseUtils.handlerSuccess(service.sendEmail(cid, payload));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

    @PostMapping("get-invoice-and-tax-status")
    @ActionMapping(action = Permission.VIEW)
    @Operation(summary = "Send Email "
            , description = "Send Email"
            , tags = { "E Invoice" }
    )
    @Parameter(in = ParameterIn.HEADER, description = "Addition Key to bypass authen", name = "key"
            , schema = @Schema(implementation = String.class))
    protected ResponseEntity getInvoiceAndTaxStatus(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid") Long cid
            , @Parameter(description = "Id of User") @RequestHeader(name = "uid") String uid
            , @RequestBody Map<String, Object> payload) {
        try {
            String invoiceGuid = (String) payload.get("InvoiceGUID");
            return ResponseUtils.handlerSuccess(service.getInvoiceAndTaxStatus(cid, invoiceGuid));
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }

}

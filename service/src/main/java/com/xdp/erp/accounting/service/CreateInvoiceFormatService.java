package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.model.ArTransHeader;
import com.xdp.erp.md.share.dto.InvoiceFormatLogDTO;
import com.xdp.lib.exceptions.EntityNotFoundException;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@Log4j2
public class CreateInvoiceFormatService {

    private final ErpMdModuleService erpMdModuleService;

    public CreateInvoiceFormatService(ErpMdModuleService erpMdModuleService) {
        this.erpMdModuleService = erpMdModuleService;
    }

    public InvoiceFormatLogDTO create(Long cid, String uid, Long objId, Long moduleId, Long invoiceFormatId) {

        InvoiceFormatLogDTO invoiceFormatLogDTO = new InvoiceFormatLogDTO();
        invoiceFormatLogDTO.setHeaderTransId(objId);
        invoiceFormatLogDTO.setModuleId(moduleId);
        invoiceFormatLogDTO.setInvoiceFormatId(invoiceFormatId);

        return erpMdModuleService.createInvoiceFormatLog(cid, uid, invoiceFormatLogDTO);
    }




}

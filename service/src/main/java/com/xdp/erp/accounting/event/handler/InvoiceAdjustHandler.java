package com.xdp.erp.accounting.event.handler;

import com.xdp.erp.accounting.service.GlTransHeaderService;
import com.xdp.erp.accounting.share.dto.CreateGlTransHeader;
import com.xdp.kafka.dto.EventRequest;
import com.xdp.kafka.handler.AbstractHandler;
import com.xdp.lib.tenant.TenantManager;
import com.xdp.lib.tenant.TenantNotFoundException;
import com.xdp.lib.utils.MapperUtils;
import com.xdp.lib.utils.StaticContextAccessor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.stereotype.Service;

import java.util.List;

@Slf4j
@Service
public class InvoiceAdjustHandler extends AbstractHandler<List<CreateGlTransHeader>> {

    private GlTransHeaderService getGlTransHeaderService() {
        return StaticContextAccessor.getBean(GlTransHeaderService.class);
    }

    // Event su kien
    @Override
    public String getType() {
        return "InvoiceAdjustDiffToGl";
    }

    @Override
    public Object process(EventRequest<List<CreateGlTransHeader>> record) {
        if (ObjectUtils.isEmpty(record)) {
            return null;
        }
        Long cid = record.getCompanyId();
        try {
            setTenant(cid);
            List<CreateGlTransHeader> payload = MapperUtils.map(record.getPayload(),CreateGlTransHeader.class);
            if (ObjectUtils.isNotEmpty(payload)) {
                log.info("---> InvoiceAdjustHandler.process() ---> Processing...");
                return getGlTransHeaderService().createMulti(record.getCompanyId(),null, payload);
            }
        } catch (TenantNotFoundException e) {
            log.error("---> Tenant not found: {}", e.getMessage(), e);
        } catch (Exception e) {
            log.error("---> Message Error: {}", e.getMessage(), e);
        }
        return null;
    }

    private void setTenant(Long cid) throws TenantNotFoundException {
        StaticContextAccessor.getBean(TenantManager.class).setCurrentTenant(String.valueOf(cid));
    }

}

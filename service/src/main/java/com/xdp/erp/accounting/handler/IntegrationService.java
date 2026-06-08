package com.xdp.erp.accounting.handler;

import com.xdp.erp.accounting.dto.GlTransHeaderDTO;
import com.xdp.erp.accounting.model.GlTransHeader;
import com.xdp.erp.accounting.service.GlTransHeaderService;
import com.xdp.erp.accounting.share.dto.CreateGlTransHeader;
import com.xdp.kafka.dto.EventRequest;
import com.xdp.kafka.service.EventPublish;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.tenant.TenantManager;
import com.xdp.lib.utils.CompareUtil;
import com.xdp.lib.utils.StaticContextAccessor;
import io.vertx.core.json.JsonObject;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

@Service
@Slf4j
public class IntegrationService {
    @Autowired
    EventPublish eventPublish;

    @Value("${nspace.service.erp.gl.sync.topic:co-service-v3}")
    String erpAccountingTopic;

    @Value("${nspace.service.erp.gl.sync.event:CREATE_CO}")
    String eventApGl;


    @Transactional(readOnly = true, propagation = Propagation.REQUIRES_NEW)
    public void syncCo(RequestContext requestContext, String type, GlTransHeader glTransHeader) {
        try {
            getTenantManager().setCurrentTenant(requestContext.getCompanyId().toString());
            if (CompareUtil.compare(type, "CO")) {
                CreateGlTransHeader glHeader = getGlTransHeaderService().getDetailShare(requestContext, glTransHeader);
                 publishToGL(requestContext, eventApGl, JsonObject.mapFrom(glHeader).getMap());
            }
        } catch (Exception ex) {
            log.error("sync erp gl error", ex);
        }
    }

    private void publishToGL(RequestContext requestContext, String event, Map<String, Object> data) {
        EventRequest<Map<String, Object>> eventRequest = new EventRequest<>();
        eventRequest.setCompanyId(requestContext.getCompanyId());
        eventRequest.setEvent(event);
        eventRequest.setPayload(data);
        eventPublish.publish(erpAccountingTopic, requestContext.getCompanyId(), eventRequest);

        log.info("---> Published to GL event to topic {}: {}", erpAccountingTopic, eventRequest);
    }

    public TenantManager getTenantManager() {
        return StaticContextAccessor.getBean(TenantManager.class);
    }

    public GlTransHeaderService getGlTransHeaderService() {
        return StaticContextAccessor.getBean(GlTransHeaderService.class);
    }

}

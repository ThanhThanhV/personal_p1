package com.xdp.erp.accounting.handler;

import com.xdp.erp.accounting.service.GlTransHeaderService;
import com.xdp.kafka.dto.EventRequest;
import com.xdp.kafka.handler.AbstractHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReSyncHandlerMd extends AbstractHandler<Map<String, Object>> {
    private static String TYPE = "CREATE_GL_SCM";
    private final GlTransHeaderService glTransHeaderService;

    @Override
    public String getType() {
        return TYPE;
    }

    @Override
    public Object process(EventRequest<Map<String, Object>> request) {
        try {
            Map<String, Object> mapper = request.getPayload();
            String entity = (String) mapper.get("entity");
            String action = (String) mapper.get("action");
            Map<String, Object> data = (Map<String, Object>) mapper.get("data");
            Long companyId = Long.valueOf(
                    String.valueOf(data.getOrDefault("companyId", "0")));
            log.info("ReSyncHandler processing action: {} ", action);
            log.info("ReSyncHandler processing entity: {}", entity);
            if (entity != null && data != null) {
                log.info("ReSyncHandler processing data: {} ", data);
                switch (entity) {
                    case "GLCreate":
                        handleVendorReSync(companyId, data);
                        break;
                }
            }
        } catch (Exception ex) {
            log.error("error: ", ex);
        }
        return null;
    }

    public void handleVendorReSync(Long companyId, Map<String, Object> data) {
        String uid = data.get("updateBy") != null ? data.get("updateBy").toString() : "system";
        glTransHeaderService.createGlTransSCM(companyId, uid, data);
    }
}

package com.xdp.erp.accounting.handler;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.erp.accounting.service.GlTransHeaderService;
import com.xdp.erp.accounting.share.dto.CreateGlTransHeader;
import com.xdp.erp.md.share.utils.Constants;
import com.xdp.kafka.dto.EventRequest;
import com.xdp.kafka.handler.AbstractHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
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

    @Autowired
    private ObjectMapper objectMapper;

    @Override
    public Object process(EventRequest<Map<String, Object>> request) {
        try {
            Map<String, Object> mapper = request.getPayload();
            CreateGlTransHeader createGlTransHeader = new CreateGlTransHeader();
            createGlTransHeader = objectMapper.convertValue(mapper, CreateGlTransHeader.class);
            createGlTransHeader.setCompanyId(request.getCompanyId());
            createGlTransHeader.setFuncType(Constants.FUNC_TYPE.gl.v());
            String event = request.getEvent();
            if (event != null) {
                log.info("ReSyncHandler processing data: {} ", event);
                switch (event) {
                    case "CREATE_GL_SCM":
                        handleVendorReSync(request.getCompanyId(), createGlTransHeader);
                        break;
                }
            }
        } catch (Exception ex) {
            log.error("error: ", ex);
        }
        return null;
    }

    public void handleVendorReSync(Long companyId, CreateGlTransHeader createGlTransHeader) {
        String uid = createGlTransHeader.getCreateBy() != null ? createGlTransHeader.getCreateBy() : "system";
        glTransHeaderService.createGlTransSCM(companyId, uid, createGlTransHeader);
    }
}

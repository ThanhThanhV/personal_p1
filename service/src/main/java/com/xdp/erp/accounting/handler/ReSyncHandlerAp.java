package com.xdp.erp.accounting.handler;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.erp.accounting.request.CreateApTransHeaderDTO;
import com.xdp.erp.accounting.service.ApTransHeaderService;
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
public class ReSyncHandlerAp extends AbstractHandler<Map<String, Object>> {
    private static String TYPE = "CREATE_AP_SCM";
    private final ApTransHeaderService apTransHeaderService;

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
            CreateApTransHeaderDTO createApTransHeaderDTO = new CreateApTransHeaderDTO();
            createApTransHeaderDTO = objectMapper.convertValue(mapper, CreateApTransHeaderDTO.class);
            createApTransHeaderDTO.setCompanyId(request.getCompanyId());
            String event = request.getEvent();
            if (event != null) {
                log.info("ReSyncHandler processing data: {} ", event);
                switch (event) {
                    case "CREATE_AP_SCM":
                        handleVendorReSync(request.getCompanyId(), createApTransHeaderDTO);
                        break;
                }
            }
        } catch (Exception ex) {
            log.error("error: ", ex);
        }
        return null;
    }

    public void handleVendorReSync(Long companyId, CreateApTransHeaderDTO createApTransHeaderDTO) {
        String uid = createApTransHeaderDTO.getCreateBy() != null ? createApTransHeaderDTO.getCreateBy() : "system";
        apTransHeaderService.createApTransSCM(companyId, uid, createApTransHeaderDTO);
    }
}

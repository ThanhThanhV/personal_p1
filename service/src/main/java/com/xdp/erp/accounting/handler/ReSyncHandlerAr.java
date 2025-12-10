package com.xdp.erp.accounting.handler;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.erp.accounting.request.CreateArTransHeaderDTO;
import com.xdp.erp.accounting.service.ArTransHeaderService;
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
public class ReSyncHandlerAr extends AbstractHandler<Map<String, Object>> {
    private static String TYPE = "CREATE_AR_SCM";
    private final ArTransHeaderService arTransHeaderService;

    @Override
    public String getType() {
        return TYPE;
    }

    @Autowired
    private ObjectMapper objectMapper;

    @Override
    public Object process(EventRequest<Map<String, Object>> request) {
        log.error("ReSyncHandler processing data: {} ", request);
        try {
            Map<String, Object> mapper = request.getPayload();
            CreateArTransHeaderDTO createArTransHeaderDTO = arTransHeaderService.mapRequestSCMToCreateArTransHeaderDTO(request.getCompanyId(), mapper);
            String event = request.getEvent();
            if (event != null) {
                log.info("ReSyncHandler processing data: {} ", event);
                switch (event) {
                    case "CREATE_AR_SCM":
                        handleVendorReSync(request.getCompanyId(), createArTransHeaderDTO);
                        break;
                }
            }
        } catch (Exception ex) {
            log.error("error: ", ex);
        }
        return null;
    }

    public void handleVendorReSync(Long companyId, CreateArTransHeaderDTO createArTransHeaderDTO) {
        String uid = createArTransHeaderDTO.getCreateBy() != null ? createArTransHeaderDTO.getCreateBy() : "system";
        arTransHeaderService.createGeneralWithoutValid(companyId, uid, createArTransHeaderDTO);
    }
}

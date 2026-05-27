package com.xdp.erp.accounting.handler;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.erp.accounting.model.GlTransHeader;
import com.xdp.erp.accounting.request.oldMd.ApproveTransactionRequest;
import com.xdp.erp.accounting.service.GlTransHeaderService;
import com.xdp.erp.accounting.share.dto.CreateGlTransHeader;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.kafka.dto.EventRequest;
import com.xdp.kafka.handler.AbstractHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.text.ParseException;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReSyncHandlerBank extends AbstractHandler<Map<String, Object>> {
    private static String TYPE = "BANK-SYNC";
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
            String event = mapper.get("event") != null ? mapper.get("event").toString() : "BIDV";
            if (event != null) {
                log.info("ReSyncHandler processing data: {} ", event);
                switch (event) {
                    case "event":
                        break;
                    default:
                        log.info("No handler for event: {} ", event);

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

    public void handleVendorReSyncCanceled(Long companyId, String uid, Long glTransHeaderId) {
        GlTransHeader glTransHeader = glTransHeaderService.cancel(companyId, uid, glTransHeaderId, 3, 1);
        ApproveTransactionRequest approveTransactionRequest = new ApproveTransactionRequest();
        if (glTransHeader.getId() != null) {
            approveTransactionRequest.setTransactionHeaderId(glTransHeader.getId());
            approveTransactionRequest.setTransactionHeaderStage(Constants.TRANSACTION_HEADER_STATUS.approved.v());
            try {
                glTransHeaderService.changeStage(companyId, uid, approveTransactionRequest);
            } catch (ParseException e) {
                log.error("Error approve transaction header: " + e.getMessage());
            }
        }
    }
}

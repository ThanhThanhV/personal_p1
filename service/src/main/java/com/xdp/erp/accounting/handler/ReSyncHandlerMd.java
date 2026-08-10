package com.xdp.erp.accounting.handler;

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
import tools.jackson.databind.ObjectMapper;

import java.text.ParseException;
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
            String event = mapper.get("event") != null ? mapper.get("event").toString() : "CREATE_GL_SCM";
            if (event != null) {
                log.info("ReSyncHandler processing data: {} ", event);
                switch (event) {
                    case "CREATE_GL_SCM":
                        CreateGlTransHeader createGlTransHeader = new CreateGlTransHeader();
                        createGlTransHeader = objectMapper.convertValue(mapper, CreateGlTransHeader.class);
                        createGlTransHeader.setCompanyId(request.getCompanyId());
                        createGlTransHeader.setFuncType(Constants.FUNC_TYPE.gl.v());
                        log.info("[CREATE_GL_SCM] Received from INV: companyId={}, referenceDocument={}, itemCount={}",
                                request.getCompanyId(),
                                createGlTransHeader.getReferenceDocument(),
                                createGlTransHeader.getItems() != null ? createGlTransHeader.getItems().size() : 0);
                        handleVendorReSync(request.getCompanyId(), createGlTransHeader);
                        break;
                    case "CANCELED" :
                        Long companyId = request.getCompanyId();
                        String uid = mapper.get("uid") != null ? mapper.get("uid").toString() : "system";
                        Long glTransHeaderId = mapper.get("glTransHeaderId") != null ? Long.valueOf(mapper.get("glTransHeaderId").toString()) : null;
                        handleVendorReSyncCanceled(companyId, uid, glTransHeaderId);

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

package com.xdp.erp.accounting.handler;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.erp.accounting.dto.FaTransDetailsDTO;
import com.xdp.erp.accounting.request.CreateFaTransHeader;
import com.xdp.erp.accounting.service.FaTransHeaderService;
import com.xdp.erp.md.share.utils.Constants;
import com.xdp.kafka.dto.EventRequest;
import com.xdp.kafka.handler.AbstractHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReSyncHandlerFA extends AbstractHandler<Map<String, Object>> {
    private static String TYPE = "CREATE_FA_SCM";
    private final FaTransHeaderService faTransHeaderService;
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
            List<Map<String, Object>> mapList = (List<Map<String, Object>>) mapper.get("data");
            if (mapList == null || mapList.isEmpty()) {
                log.warn("No data found in the payload");
                return null;
            }
            List<CreateFaTransHeader> createFaTransHeaderList = new ArrayList<>();
            for (Map<String, Object> map : mapList) {
                CreateFaTransHeader createFaTransHeader = objectMapper.convertValue(map, CreateFaTransHeader.class);
                createFaTransHeader.setCompanyId(request.getCompanyId());
                String uid = createFaTransHeader.getCreateBy() != null ? createFaTransHeader.getCreateBy() : "system";
                createFaTransHeader.setCreateBy(uid);
                createFaTransHeader.setDescription("ReSync from SCM");
                createFaTransHeader.setTransactionStage(Constants.TRANSACTION_HEADER_STATUS.draft.v());
                createFaTransHeader.setFuncType(Constants.FUNC_TYPE.asset_acquisition.v());
                FaTransDetailsDTO detailsDTODebit = new FaTransDetailsDTO();
                detailsDTODebit.setDescription(createFaTransHeader.getDescription());
                createFaTransHeaderList.add(createFaTransHeader);
            }
            String event = request.getEvent();
            if (event != null) {
                log.info("ReSyncHandler processing data: {} ", event);
                switch (event) {
                    case "CREATE_FA_SCM":
                        handleVendorReSync(request.getCompanyId(), "system", createFaTransHeaderList);
                        break;
                }
            }
        } catch (Exception ex) {
            log.error("error: ", ex);
        }
        return null;
    }

    public void handleVendorReSync(Long companyId, String uid, List<CreateFaTransHeader> createFaTransHeader) {
        faTransHeaderService.createList(companyId, uid, createFaTransHeader);
    }
}

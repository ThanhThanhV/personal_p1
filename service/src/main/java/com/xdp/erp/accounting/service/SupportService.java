package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.utils.ConstantsAccounting;
import com.xdp.erp.accounting.utils.DateTimeUtils;
import com.xdp.fm.sdk.utils.StringUtils;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.MapUtils;
import com.xdp.md.sdk.MdServiceShare;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import com.xdp.erp.accounting.utils.Constants;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = lombok.AccessLevel.PRIVATE)
public class SupportService {
    @Value("${nspace.service.application:erp-accounting-service-v2}")
    public String application;

    final MdServiceShare mdServiceShare;

    public String generateCode(
            Long cid, String uid,
            ConstantsAccounting.EntityType entityType,
            Map<String, Object> dataReplace, Instant date
    ) {
        if (date == null) {
            date = Instant.now();
        }
        String dateStr = DateTimeUtils.formatDate(date, "yyyy-MM-dd'T'HH:mm:ssZ");
        Map<String, Object> payload = new HashMap<>();
        payload.put("application", this.application);
        payload.put("refType", "autoCode");
        payload.put("refId", entityType.getValue());
        payload.put("date", dateStr);

        if (MapUtils.isNotEmpty(dataReplace)) {
            payload.put("dataReplace", dataReplace);
        }

        try {
            String code = mdServiceShare.genCodeByRef(cid, uid, payload, true);
            if (StringUtils.isBlank(code)) {
                throw new BusinessException(Constants.ValidationCode.not_found_config_generate_code);
            }
            return code;
        } catch (Exception e) {
            log.error("---> SupportService.generateCode() ---> Error generating code for entityType [{}]: {}", entityType, e.getMessage(), e);
            throw new BusinessException(
                    "error_generate_code",
                    "[MD-Service]",
                    e.getMessage()
            );
        }
    }
}

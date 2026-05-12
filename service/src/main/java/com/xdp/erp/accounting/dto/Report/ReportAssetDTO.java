package com.xdp.erp.accounting.dto.Report;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.util.CollectionUtils;

import java.math.BigDecimal;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ReportAssetDTO {
    private Long id;
    private String assetCode;
    private String assetName;
    private String groupName;
    private String organizationName;
    @Builder.Default
    private BigDecimal currentValue = BigDecimal.ZERO;
    private Integer assetStatus;
    private Integer usefulLife;
    private Integer expiredUl;
    @Builder.Default
    private BigDecimal accumulatedDepr = BigDecimal.ZERO;
    @Builder.Default
    private BigDecimal remainAmount = BigDecimal.ZERO;
    @Builder.Default
    private BigDecimal quantity = BigDecimal.ZERO;
    private Instant startDeprDate;
    private Integer deprMethod;
    private Boolean deprSituation;

    public static List<ReportAssetDTO> parseResultReportAssetDTO(List<Map<String, Object>> list) {
        List<ReportAssetDTO> result = new ArrayList<>();
        SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd");
        if (!CollectionUtils.isEmpty(list)) {
            for (Map<String, Object> obj : list) {
                ReportAssetDTO item = new ReportAssetDTO();
                item.setId(Long.valueOf(String.valueOf(obj.get("id"))));
                item.setAssetCode(String.valueOf(obj.get("assetCode")));
                item.setAssetName(String.valueOf(obj.get("assetName")));
                item.setGroupName(String.valueOf(obj.get("groupName")));
                item.setOrganizationName(String.valueOf(obj.get("organizationName")));
                item.setCurrentValue(obj.get("currentValue") != null ? new BigDecimal(String.valueOf(obj.get("currentValue"))) : BigDecimal.ZERO);
                item.setAssetStatus(obj.get("assetStatus") != null ? Integer.valueOf(String.valueOf(obj.get("assetStatus"))) : null);
                item.setUsefulLife(obj.get("usefulLife") != null ? Integer.valueOf(String.valueOf(obj.get("usefulLife"))) : 0);
                item.setExpiredUl(obj.get("expiredUl") != null ? Integer.valueOf(String.valueOf(obj.get("expiredUl"))) : 0);
                item.setAccumulatedDepr(obj.get("accumulatedDepr") != null ? new BigDecimal(String.valueOf(obj.get("accumulatedDepr"))) : BigDecimal.ZERO);
                item.setRemainAmount(obj.get("remainAmount") != null ? new BigDecimal(String.valueOf(obj.get("remainAmount"))) : BigDecimal.ZERO);
                item.setQuantity(obj.get("quantity") != null ? new BigDecimal(String.valueOf(obj.get("quantity"))) : BigDecimal.ZERO);
                item.setDeprMethod(obj.get("deprMethod") != null ? Integer.valueOf(String.valueOf(obj.get("deprMethod"))) : null);
                item.setDeprSituation(obj.get("deprSituation") != null ? Boolean.valueOf(String.valueOf(obj.get("deprSituation"))) : null);
                try {
                    item.setStartDeprDate(obj.get("startDeprDate") != null ? df.parse(String.valueOf(obj.get("startDeprDate"))).toInstant() : null);
                } catch (Exception ex) {
                }

                result.add(item);
            }
        }
        return result;
    }
}

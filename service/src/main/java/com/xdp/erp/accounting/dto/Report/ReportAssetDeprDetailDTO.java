package com.xdp.erp.accounting.dto.Report;

import com.xdp.erp.accounting.utils.DateTimeUtils;
import com.xdp.erp.md.share.base.XDPBaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Date;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class ReportAssetDeprDetailDTO extends XDPBaseDTO {

    private Long id;
    private Long assetDeprHeaderId;
    private Long assetId;
    private BigDecimal deprAmount = BigDecimal.ZERO;

    private BigDecimal quantity;
    private String assetCode;
    private String assetName;
    private Long unitId;
    private String unitName;
    private BigDecimal currentValue;
    private Integer usefulLife;
    private Integer expiredUl;
    private Date startDeprDate;
private BigDecimal startDeprAmount;
    private BigDecimal accumulatedDepr;

    private BigDecimal remainAmount;

    private Long assetGroupId;
    private String assetGroupName;
    private Integer assetType;
    private Long organizationId;
    private String organizationName;
    private Long inchargeUserId;
    private String inchargeUserName;
    private Integer state;
    private Integer assetStatus;

}

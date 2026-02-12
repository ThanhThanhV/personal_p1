package com.xdp.erp.accounting.dto;

import com.xdp.erp.accounting.request.CreateFaTransHeader;
import com.xdp.erp.accounting.utils.DateTimeUtils;
import com.xdp.erp.md.share.base.XDPBaseDTO;
import com.xdp.erp.md.share.dto.AssetDTO;
import com.xdp.erp.md.share.utils.Constants;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import jakarta.persistence.Column;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.LocalDate;
import java.util.Date;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class AssetDeprDetailDTO extends XDPBaseDTO {

    private Long id;
    private Long assetDeprHeaderId;
    private Long assetId;
    private Integer sequence;
    private BigDecimal deprAmount = BigDecimal.ZERO;
    private Long segmentValueId;

    private BigDecimal quantity;
    private String assetCode;
    private String assetName;
    private Long unitId;
    private String unitName;
    private BigDecimal currentValue;
    private Integer usefulLife;
    private Integer expiredUl;
    private Date startDeprDate;
    private Long valueAccount;
    private Long deprAccount;
    private Long expenseAccount;
    private BigDecimal accumulatedDepr;
    private String valueAccountName;
    private String expenseAccountName;
    private String valueAccountCode;
    private String deprAccountCode;
    private String deprAccountName;
    private String expenseAccountCode;
    private String segmentValueName;
    private BigDecimal remainAmount;
    private Date periodStartDate;
    private Long assetGroupId;
    private Integer assetType;
    private Long organizationId;
    private Long inchargeUserId;
    private Integer state;
    private LocalDate postingDateTrunc;
    private String postingDateFormat;

    private Long activityCenterId;
    private Long segment01 = 0L;
    private Long segment02 = 0L;
    private Long segment03 = 0L;
    private Long segment04 = 0L;
    private Long segment05 = 0L;
    private Long segment06 = 0L;
    private Long segment07 = 0L;
    private Long segment08 = 0L;
    private Long segment09 = 0L;
    private Long segment10 = 0L;
    private Date startDepreciationDate;
    private Date endDepreciationDate;


    public AssetDeprDetailDTO(Long assetId,BigDecimal deprAmount,String postingDateFormat,Date postingDateTrunc){
        this.assetId = assetId;
        this.deprAmount = deprAmount;
        this.postingDateFormat = postingDateFormat;
        this.postingDateTrunc = DateTimeUtils.convertToLocalDate(postingDateTrunc);
    }
}

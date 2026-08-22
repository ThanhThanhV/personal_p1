package com.xdp.erp.accounting.new_feature.dto;

import com.xdp.erp.accounting.model.ApTransDetails;
import com.xdp.erp.accounting.model.ArTransDetails;
import com.xdp.md.sdk.dto.erp.XDPBaseDTO;
import com.xdp.lib.utils.MapperUtils;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class TreasuryDetailsDTO extends XDPBaseDTO {
    private Long id;
    private Long treasuryHeaderId;  // id của treasury header
    private Long accountId;  // tài khoản
    private String description;  // mô tả
    private Integer recordType;  // loại bản ghi (1: nợ, 2: có)
    private BigDecimal transactionAmount;
    private BigDecimal localAmount;
    private BigDecimal baseAmount;
    private Boolean isAuto;
    private Integer indexItem;
    private Long referenceItemId; // id tham chiếu đến bảng khác (nếu có)
    private String exchangeRateType;  // loai ty gia
    private BigDecimal exchangeRate;  // ty gia
    // Có phải dòng thuế hay không
    private Boolean isTax;
    // id loại thuế
    private Long taxId;

    public static TreasuryDetailsDTO toThTransDetailsDTO(ApTransDetails request,
                                                        TreasuryHeaderDTO treasuryHeaderDTO) {

        TreasuryDetailsDTO result = new TreasuryDetailsDTO();

        MapperUtils.copyWithoutAudit(request, result);
        result.setLocalAmount(request.getLocalAmount());
        result.setTransactionAmount(request.getBaseAmount());
        result.setTreasuryHeaderId(treasuryHeaderDTO.getId());

        return result;

    }

    public static TreasuryDetailsDTO toThTransDetailsDTO(ArTransDetails request,
                                                         TreasuryHeaderDTO treasuryHeaderDTO) {

        TreasuryDetailsDTO result = new TreasuryDetailsDTO();

        MapperUtils.copyWithoutAudit(request, result);
        result.setLocalAmount(request.getLocalAmount());
        result.setTransactionAmount(request.getBaseAmount());
        result.setTreasuryHeaderId(treasuryHeaderDTO.getId());

        return result;

    }
}

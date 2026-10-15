package com.xdp.erp.accounting.new_feature.dto.request;

import com.xdp.erp.accounting.new_feature.dto.TreasuryHeaderDTO;
import com.xdp.erp.accounting.new_feature.dto.TreasuryPaymentDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.util.List;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class CreateTreasuryHeaderPayment {
    private List<String> fieldErrors;
    private List<String> errorMessage;
    private String no;

    private TreasuryPaymentDTO treasuryPayment;
    private TreasuryHeaderDTO treasuryHeader;
}

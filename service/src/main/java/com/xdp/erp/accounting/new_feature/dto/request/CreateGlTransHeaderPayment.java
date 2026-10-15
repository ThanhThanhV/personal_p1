package com.xdp.erp.accounting.new_feature.dto.request;

import com.xdp.erp.accounting.new_feature.dto.TreasuryPaymentDTO;
import com.xdp.erp.accounting.share.dto.CreateGlTransHeader;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.util.List;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class CreateGlTransHeaderPayment {
    private List<String> fieldErrors;
    private List<String> errorMessage;
    private String no;

    private TreasuryPaymentDTO treasuryPayment;
    private CreateGlTransHeader createGlTransHeader;
}

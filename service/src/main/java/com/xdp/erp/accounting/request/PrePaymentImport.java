package com.xdp.erp.accounting.request;

import com.xdp.erp.accounting.model.CoElementDetail;
import com.xdp.erp.accounting.model.PrePayment;
import com.xdp.erp.accounting.model.PrePaymentAllo;
import com.xdp.erp.accounting.model.PrePaymentSetting;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PrePaymentImport {
    private PrePayment prePayment;
    private List<PrePaymentSetting> prePaymentSettings;
    private List<PrePaymentAllo> prePaymentAllos;
    private List<CoElementDetail> coElementDetails;
}

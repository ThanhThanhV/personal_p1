package com.xdp.erp.accounting.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class RecordPeriodicAllocationRequest {
    private Integer month;
    private Integer year;
    private Long transactionTypeId;
    private Long documentTypeId;
    private Long invoiceFormatId;
    List<PrePaymentSettingDTO> prePaymentSettings;
}

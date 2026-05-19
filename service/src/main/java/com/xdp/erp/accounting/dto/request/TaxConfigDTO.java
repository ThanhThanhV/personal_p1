package com.xdp.erp.accounting.dto.request;

import com.xdp.erp.accounting.dto.Report.TaxConfigItemDTO;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class TaxConfigDTO {

    /** Mã báo cáo: BCTHTC / BCKQKD / BCLCTTTT / BCLCTTGT / NGHIA_VU_THUE */
    private String reportCode;

    private String reportName;

    private String reportType;

    private Long coaId;

    private List<TaxConfigItemDTO> items;
}

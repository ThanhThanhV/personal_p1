package com.xdp.erp.accounting.dto.Report;

import com.xdp.erp.accounting.dto.FaTransHeaderDTO;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.util.CollectionUtils;

import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ReportFaTransDTO {
    private List<FaTransHeaderDTO> faTransHeaders;
    private List<ReportFiscalYearAssetDepr> fiscalYearAssetDepr;
}

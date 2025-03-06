package com.xdp.erp.accounting.dto.reportDetailAccount;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;
import java.util.List;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ReportDetailAccountDTO {

    private BigDecimal ptdOpenAmount = BigDecimal.ZERO;
    private List<DetailAccountDTO> detailAccountDTOs;
    private BigDecimal totalDebitAmount = BigDecimal.ZERO;
    private BigDecimal totalCreditAmount = BigDecimal.ZERO;
    private BigDecimal ptdEndAmount = BigDecimal.ZERO;

    Long accountId;
    String accountCode;
    String accountName;

    String search = ""; //tìm kiếm theo từ khóa
}

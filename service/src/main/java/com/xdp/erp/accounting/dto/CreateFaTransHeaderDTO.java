package com.xdp.erp.accounting.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class CreateFaTransHeaderDTO {
    @NotNull
    private Date docDate; // Ngày chứng từ
    @NotNull
    private Date postingDate; // Ngày hạch toán
    @NotNull
    private Long documentTypeId; // loại chứng từ
    @NotNull
    private Long transactionTypeId; // loại giao dịch
    @NotNull
    private BigDecimal exchangeRate; // tỷ giá
    @NotNull
    private Long sobId; // sổ kế toán
    @NotNull
    private Long periodId; // kỳ hạch toán
    @NotNull
    private Long currencyId;

    @NotEmpty
    List<CreateFaTransHeaderDetailDTO> details;

}


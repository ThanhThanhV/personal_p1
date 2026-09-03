package com.xdp.erp.accounting.share.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.util.List;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class CreateGlTransHeader extends GlTransHeaderDTO {
    private List<GlTransDetailsDTO> items;
    private List<String> fieldErrors;
    private List<String> errorMessage;
    private String no;

    /**
     * Bút toán ngoại bảng: chỉ hạch toán 1 vế (Nợ HOẶC Có), không có vế đối ứng thật.
     * true → bỏ qua check tổng Nợ = tổng Có khi validate, và items phải có đúng 1 dòng.
     * null/false → hành vi hạch toán thường (double-entry) như cũ.
     */
    private Boolean isOffBalanceEntry;
}


package com.xdp.erp.accounting.new_feature.dto.request;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BulkUpdateForecastItemsReq {
    @JsonAlias({"forecastHeaderId", "headerId"})
    private Long forecastHeaderId;

    @Valid
    @Size(max = 500, message = "addedItems size must not exceed 500")
    private List<AddForecastItemReq> addedItems;

    @Valid
    @Size(max = 500, message = "itemStatusUpdates size must not exceed 500")
    private List<ItemStatusUpdateDTO> itemStatusUpdates;

    @Valid
    @Size(max = 500, message = "deletedItems size must not exceed 500")
    private List<ItemDeleteDTO> deletedItems;

    @Valid
    @Size(max = 500, message = "detailAmountUpdates size must not exceed 500")
    private List<DetailAmountUpdateDTO> detailAmountUpdates;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ItemStatusUpdateDTO {
        @NotNull(message = "itemId is required")
        private Long itemId;

        @Size(max = 50)
        private String cashflowTypeCode;

        @Min(0)
        @Max(1)
        private Integer status; // 1: Sử dụng, 0: Ngưng sử dụng

        private BigDecimal amount; // Cho phép nhập/điều chỉnh số tiền dự báo của item trên giao diện
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ItemDeleteDTO {
        @NotNull(message = "itemId is required")
        private Long itemId;

        @Size(max = 50)
        private String cashflowTypeCode;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DetailAmountUpdateDTO {
        private Long detailId;

        @Size(max = 50)
        private String cashflowTypeCode;

        @NotNull(message = "forecastAmount is required")
        private BigDecimal forecastAmount; // Cho phép nhập trực tiếp số tiền dự báo (cho chỉ tiêu MANUAL hoặc tùy chỉnh)
    }
}

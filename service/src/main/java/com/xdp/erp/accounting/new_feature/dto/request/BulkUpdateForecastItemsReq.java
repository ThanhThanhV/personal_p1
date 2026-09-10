package com.xdp.erp.accounting.new_feature.dto.request;

import lombok.Data;

import java.util.List;

@Data
public class BulkUpdateForecastItemsReq {
    private List<AddForecastItemReq> addedItems;
    private List<ItemStatusUpdateDTO> itemStatusUpdates;
    private List<ItemDeleteDTO> deletedItems;

    @Data
    public static class ItemStatusUpdateDTO {
        private Long itemId;
        private String cashflowTypeCode;
        private Integer status; // 1: Sử dụng, 0: Ngưng sử dụng
    }

    @Data
    public static class ItemDeleteDTO {
        private Long itemId;
        private String cashflowTypeCode;
    }
}

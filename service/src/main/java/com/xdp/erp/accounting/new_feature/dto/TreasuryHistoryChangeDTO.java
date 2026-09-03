package com.xdp.erp.accounting.new_feature.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TreasuryHistoryChangeDTO {

    private String type;

    /**
     * PROFILE / INTEREST / FORECAST...
     */
    private String entity;

    /**
     * ID của entity.
     */
    private Long id;

    /**
     * Dùng cho UPDATE.
     */
    private String field;

    /**
     * Giá trị cũ.
     */
    private Object oldValue;

    /**
     * Giá trị mới.
     */
    private Object newValue;

    /**
     * Dùng cho ADD / REMOVE.
     */
    private Object data;
}

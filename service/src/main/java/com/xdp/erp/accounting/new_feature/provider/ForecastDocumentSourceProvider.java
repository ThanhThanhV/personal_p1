package com.xdp.erp.accounting.new_feature.provider;

import com.xdp.erp.accounting.new_feature.dto.AvailableForecastDocumentDTO;

import java.util.List;

public interface ForecastDocumentSourceProvider {

    /**
     * Tên nguồn chứng từ: "AR", "SO", "AP", "PO", "LOAN"...
     */
    String getSource();

    /**
     * Kiểm tra provider này có tương thích với tính chất dòng tiền ("inflow" hoặc "outflow") hay không
     */
    boolean supportsNature(String nature);

    /**
     * Thu thập danh sách chứng từ khả dụng theo tiêu chí tìm kiếm
     */
    List<AvailableForecastDocumentDTO> fetchDocuments(DocumentSearchCriteria criteria);
}

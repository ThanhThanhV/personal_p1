package com.xdp.erp.accounting.request;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.time.Instant;
import java.util.List;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class AssetTrackingReportRequest {
    private Long fiscalYear;// năm
    private Long assetGroupId;// id nhóm tài sản
    private Instant datePicker;// ngày lập
    private Long sobId;// id sổ kế ton
    private Long companyId; // Đơn vị hạch toán
    private List<Integer> funcType;// loại dieu chinh

}

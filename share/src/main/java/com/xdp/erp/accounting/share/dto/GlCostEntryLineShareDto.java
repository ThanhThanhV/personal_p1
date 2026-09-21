package com.xdp.erp.accounting.share.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 1 dong chung tu/but toan GL DA DUYET cua TK 621/622/627 (chi tiet gl_trans_details, da resolve
 * accountCode qua md_service.erp_account). Tra ve boi
 * {@link com.xdp.erp.accounting.share.api.SharedGlCostEntryApi#searchCostEntries} - CHI la du lieu
 * tho, khong gom/xu ly gi them; ben nhan (mrp-service) tu doi chieu costCenter/CostPool da khai bao
 * theo accountCode de tong hop, xem B32CostCollector/CostPool.
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class GlCostEntryLineShareDto implements Serializable {
    private Long glTransHeaderId;
    private Long glTransDetailId;
    private String documentNumber;
    /** "Loai nguon" (SCR-GT-08) - loai chung tu (gl_trans_header.document_type_id), da resolve ten
     *  qua md-service. documentTypeName rong neu md-service khong tra ten (id khong hop le/da xoa). */
    private Long documentTypeId;
    private String documentTypeName;
    private String description;
    /** Ma TK (vd "6271", "6218") - luon thuoc 1 trong 3 dau TK 621/622/627 (da loc san o backend). */
    private String accountCode;
    private BigDecimal amount;
    /** 1 = No (Debit), 2 = Co (Credit) - xem Constants.TRANSACTION_RECORD_TYPE_DEBIT/CREDIT ben erp-accounting-service. */
    private Integer recordType;
}

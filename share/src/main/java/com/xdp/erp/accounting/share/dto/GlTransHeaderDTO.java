package com.xdp.erp.accounting.share.dto;

import com.xdp.erp.accounting.share.base.XDPBaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class GlTransHeaderDTO extends XDPBaseDTO {

    private Long id;

    private Long cashflowTypeId;

    private Long transactionTypeId;

    private Long documentTypeId;

    private Long exchangeRateId;

    private Long currencyId;

    private BigDecimal exchangeRate;

    private String description;

    private String documentNumber;

    private String documentNumberRoot;
    
    private String referenceDocument;

    private Instant docDate;
    
    private Instant postingDate;

    private Long sobId;

    private Long periodId;

    private Integer transactionStage;

    private Long editFromId;

    private Long sequence;

    private Long salePersonId;

    private Integer postingType;

    /**
     * FUNC_TYPE = off_balance (Constants.FUNC_TYPE) → bút toán ngoại bảng: cho phép 1..N dòng chi
     * tiết, mỗi dòng chỉ 1 vế (Nợ HOẶC Có), không có vế đối ứng thật, không yêu cầu tổng Nợ = tổng
     * Có, funcId tự self-reference = chính id header (giống funcType.gl) — đây là nguồn xác định
     * NGOẠI BẢNG DUY NHẤT cho toàn bộ luồng sau (validate, routing offsetting khi duyệt chứng từ...),
     * KHÔNG dựa vào thuộc tính account (không check account.nonReport). Client (FE) tự set giá trị
     * này khi tạo/sửa chứng từ ngoại bảng — backend không tự suy/ép funcType.
     */
    private Integer funcType;

    private Long funcId;

    private Long invoiceFormatId;

    private String approvedBy;

    private Instant approvedDate;

    private Long moduleId;

    private Long fiscalYearId;

    private Long paymentMethod;

    private Long printFormatId;

    private String printFormatNumber;

    private Long taxId;

    private Boolean taxCal;

    private String invoiceFormat;

    private String invoiceSign;

    private String invoiceNumber;

    private String url;

    private Instant invoiceDate;

    private Long partnerIssueId;

    private Integer taxCategory;

    private String namePartner;

    private String address;

    private Integer cancelStatus;

    private Long cancelFromId;

    private String application;
    
    private String state;
    private String locale;
    private String type;
    private Integer valid;
    private String objectCode;
    private Long objectId;
    private String exchangeRateType;

    private Map<String, Object> workflowConfig;
}


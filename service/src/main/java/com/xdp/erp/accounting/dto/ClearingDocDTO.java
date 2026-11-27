package com.xdp.erp.accounting.dto;
import com.xdp.erp.accounting.model.ArTransHeader;
import com.xdp.erp.accounting.model.ClearingHeader;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor

public class ClearingDocDTO {
    private Long clearingHeaderId;

    private Long clearingDetailsId;

    private Integer clearingStatus;

    private String documentNumber;

    private Instant postingDate;

    private Integer recordType;

    private Long accountId;

    private String documentNumberHeader;

    private Instant dueDate;

    private Long customerId;

    private Long vendorId;

    private BigDecimal baseAmount;

    private BigDecimal localAmount;

    // Số còn lại sau các lần thanh toán/cấn trừ một phần (giữ dấu của dòng)
    private BigDecimal remainingBaseAmount;

    private BigDecimal remainingLocalAmount;

    private String description;

    private Long exchangeRateId;

    private Long fromCurrencyId;

    private Integer debitStatus;

    // ===== Hyperlink "Số CT" (clearingHeaderId) và "Số CT gốc" (documentNumberHeader) =====

    // Loại chứng từ của "Số CT": apDocType với màn nhà cung cấp, arDocType với màn khách hàng
    private Integer apDocType;

    private Integer arDocType;

    // Dòng được tham chiếu (null / chính dòng = không tham chiếu)
    private Long referenceItemId;

    // Chứng từ gốc mà dòng tham chiếu tới; null khi không tham chiếu dòng AP/AR (vd. tham chiếu dòng nhập kho SCM)
    private Long documentHeaderId;

    // Phân hệ của chứng từ gốc: AP | AR (cấn trừ chéo có thể trỏ sang phân hệ khác)
    private String documentHeaderModule;

    private Integer documentHeaderApDocType;

    private Integer documentHeaderArDocType;
}

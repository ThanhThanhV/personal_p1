package com.xdp.erp.accounting.request;

import com.xdp.md.sdk.dto.erp.XDPBaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;

import static com.xdp.erp.accounting.utils.ExcelCommon.*;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class ApTransDetailsReq extends XDPBaseDTO {
    private Long id;

    private Long apTransHeaderId;

    private Long accountId;

    private Integer recordType;

    private BigDecimal localAmount;

    private BigDecimal baseAmount;

    private Long taxId;

    private Boolean isTax;

    private Long purchaseOrderId;

    private Long purchaseOrderItemId;

    private Integer quantity;

    private BigDecimal transferAmount;

    private String description;

    private Integer clearingStatus;

    private Integer blockStatus;

    private Long vendorId;

    private String documentNumberHeader;

    private Long referenceItemId;

    private Instant dueDate;

    private Long customerId;

    private Boolean isMoney;

    private Boolean isExchangeRateDiff;

    private Integer indexItem = 0;

    private Long segment01 = 0L;

    private Long segment02 = 0L;

    private Long segment03 = 0L;

    private Long segment04 = 0L;

    private Long segment05 = 0L;

    private Long segment06 = 0L;

    private Long segment07 = 0L;

    private Long segment08 = 0L;

    private Long segment09 = 0L;

    private Long segment10 = 0L;

    private BigDecimal taxAmount;

    private String printFormatNumberHeader;

    private Long invoiceId;

    // Phương thức setField để thiết lập trường theo chỉ số và giá trị
    public void setField(int index, String value) {
        try {
            switch (index) {
                case 0:
                    setId(parseLong(value));
                    break;
                case 1:
                    setApTransHeaderId(parseLong(value));
                    break;
                case 2:
                    setAccountId(parseLong(value));
                    break;
                case 3:
                    setRecordType(parseInteger(value));
                    break;
                case 4:
                    setLocalAmount(parseBigDecimal(value));
                    break;
                case 5:
                    setBaseAmount(parseBigDecimal(value));
                    break;
                case 6:
                    setTaxId(parseLong(value));
                    break;
                case 7:
                    setIsTax(Boolean.parseBoolean(value));
                    break;
                case 8:
                    setPurchaseOrderId(parseLong(value));
                    break;
                case 9:
                    setPurchaseOrderItemId(parseLong(value));
                    break;
                case 10:
                    setQuantity(Integer.parseInt(value));
                    break;
                case 11:
                    setTransferAmount(parseBigDecimal(value));
                    break;
                case 12:
                    setDescription(value);
                    break;
                case 13:
                    setClearingStatus(Integer.parseInt(value));
                    break;
                case 14:
                    setBlockStatus(Integer.parseInt(value));
                    break;
                case 15:
                    setVendorId(parseLong(value));
                    break;
                case 16:
                    setDocumentNumberHeader(value);
                    break;
                case 17:
                    setReferenceItemId(parseLong(value));
                    break;
                case 18:
                    setDueDate(parseStringToDate(value));
                    break;
                case 19:
                    setCustomerId(parseLong(value));
                    break;
                case 20:
                    setIsMoney(Boolean.parseBoolean(value));
                    break;
                case 21:
                    setIsExchangeRateDiff(Boolean.parseBoolean(value));
                    break;
                case 22:
                    setIndexItem(Integer.parseInt(value));
                    break;
                case 23:
                    setSegment01(parseLong(value));
                    break;
                case 24:
                    setSegment02(parseLong(value));
                    break;
                case 25:
                    setSegment03(parseLong(value));
                    break;
                case 26:
                    setSegment04(parseLong(value));
                    break;
                case 27:
                    setSegment05(parseLong(value));
                    break;
                case 28:
                    setSegment06(parseLong(value));
                    break;
                case 29:
                    setSegment07(parseLong(value));
                    break;
                case 30:
                    setSegment08(parseLong(value));
                    break;
                case 31:
                    setSegment09(parseLong(value));
                    break;
                case 32:
                    setSegment10(parseLong(value));
                    break;
                case 33:
                    setTaxAmount(new BigDecimal(value));
                    break;
                case 34:
                    setPrintFormatNumberHeader(value);
                    break;
                case 35:
                    setInvoiceId(parseLong(value));
                    break;
                default:
                    break;
            }
        } catch (NumberFormatException e) {
            System.out.println("Lỗi khi chuyển đổi giá trị: " + value);
        }
    }
}

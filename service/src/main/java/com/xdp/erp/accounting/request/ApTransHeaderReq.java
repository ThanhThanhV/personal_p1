package com.xdp.erp.accounting.request;

import com.xdp.erp.md.share.base.XDPBaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.apache.commons.lang3.ObjectUtils;

import java.math.BigDecimal;
import java.util.Date;

import static com.xdp.erp.accounting.utils.ExcelCommon.*;
import static com.xdp.erp.accounting.utils.ExcelCommon.parseStringToDate;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class ApTransHeaderReq extends XDPBaseDTO {
    private Long id;

    private Long vendorId;

    private Long vendorPoId;

    private Long termId;

    private Long transactionTypeId;

    private Long documentTypeId;

    private Long exchangeRateId;

    private BigDecimal exchangeRate = BigDecimal.ZERO;

    private Integer apType;

    private Integer postingType;

    private Long vatTaxId;

    private Long citTaxId;

    private String documentNumber;

    private String purchaseOrderIds;

    private String referenceDocument;

    private Integer cancelStatus;

    private String rootDocumentNumber;

    private Date docDate;

    private Date postingDate;

    private Long periodId;

    private String description;

    private Date dueDate;

    private Long sobId;

    private Integer transStage;

    private BigDecimal creditAmount;

    private BigDecimal debitAmount;

    private BigDecimal discountAmount;

    private Long moduleId;

    private Boolean taxCal;

    private Long salePersonId;

    private Boolean internalTransaction;

    private Long internalUnit;

    private Long houseBankId;

    private Long accountBank;

    private BigDecimal paymentAmount;

    private Integer paymentMethod;

    private Long salePersonIdReceive;

    private Date baseLineDate;

    private String approveBy;

    private Date approveDate;

    private Long invoiceId;

    private Long invoiceFormatId;

    private Integer apDocType;

    private Boolean isClearing;

    private Boolean isPaymentBlock;

    private Long partnerIssueId;

    private Integer taxCategory;

    private Long fromCurrencyId;

    private Long fiscalYearId;

    private Long clearingHeaderId;

    private Long version;

    private Boolean isOrderCost;

    private String printFormatNumber;

    private Long printFormatId;

    // Phương thức setField để thiết lập trường theo chỉ số và giá trị
    public void setField(int index, String value) {
        try {
            switch (index) {
                case 0:
                    setId(parseLong(value));
                    break;
                case 1:
                    setVendorId(Long.parseLong(value));
                    break;
                case 2:
                    setVendorPoId(Long.parseLong(value));
                    break;
                case 3:
                    setTermId(Long.parseLong(value));
                    break;
                case 4:
                    setTransactionTypeId(Long.parseLong(value));
                    break;
                case 5:
                    setDocumentTypeId(Long.parseLong(value));
                    break;
                case 6:
                    setExchangeRateId(Long.parseLong(value));
                    break;
                case 7:
                    setExchangeRate(BigDecimal.valueOf(Long.parseLong(value)));
                    break;
                case 8:
                    setApType(Integer.parseInt(value));
                    break;
                case 9:
                    setPostingType(Integer.parseInt(value));
                    break;
                case 10:
                    setVatTaxId(Long.parseLong(value));
                    break;
                case 11:
                    setCitTaxId(Long.parseLong(value));
                    break;
                case 12:
                    setDocumentNumber(value);
                    break;
                case 13:
                    setPurchaseOrderIds(value);
                    break;
                case 14:
                    setReferenceDocument(value);
                    break;
                case 15:
                    setCancelStatus(Integer.parseInt(value));
                    break;
                case 16:
//                    setRootDocumentNumber(value);
                    break;
                case 17:
                    setDocDate(parseStringToDate(value));
                    break;
                case 18:
                    setPostingDate(parseStringToDate(value));
                    break;
                case 19:
                   setPeriodId(Long.parseLong(value));
                    break;
                case 20:
                   setDescription(value);
                    break;
                case 21:
                    setDueDate(parseStringToDate(value));
                    break;
                case 22:
                   setSobId(Long.parseLong(value));
                    break;
                case 23:
                    setTransStage(Integer.parseInt(value));
                    break;
                case 24:
                    setCreditAmount(new BigDecimal(value));
                    break;
                case 25:
                    setDebitAmount(new BigDecimal(value));
                    break;
                case 26:
                    setDiscountAmount(new BigDecimal(value));
                    break;
                case 27:
                    setModuleId(Long.parseLong(value));
                    break;
                case 28:
                    setTaxCal(Boolean.parseBoolean(value));
                    break;
                case 29:
                    setSalePersonId(Long.parseLong(value));
                    break;
                case 30:
                    setInternalTransaction(Boolean.parseBoolean(value));
                    break;
                case 31:
                    setInternalUnit(Long.parseLong(value));
                    break;
                case 32:
                    setHouseBankId(Long.parseLong(value));
                    break;
                case 33:
                    setAccountBank(Long.parseLong(value));
                    break;
                case 34:
                    setPaymentAmount(new BigDecimal(value));
                    break;
                case 35:
                    setPaymentMethod(Integer.parseInt(value));
                    break;
                case 36:
                    setSalePersonIdReceive(Long.parseLong(value));
                    break;
                case 37:
                    setBaseLineDate(parseStringToDate(value));
                    break;
                case 38:
                    setApproveBy(value);
                    break;
                case 39:
                    setApproveDate(parseStringToDate(value));
                    break;
                case 40:
                    setInvoiceId(Long.parseLong(value));
                    break;
                case 41:
                    setInvoiceFormatId(Long.parseLong(value));
                    break;
                case 42:
                    setApDocType(Integer.parseInt(value));
                    break;
                case 43:
                    setIsClearing(Boolean.parseBoolean(value));
                    break;
                case 44:
                    setIsPaymentBlock(Boolean.parseBoolean(value));
                    break;
                case 45:
                    setPartnerIssueId(Long.parseLong(value));
                    break;
                case 46:
                    setTaxCategory(Integer.parseInt(value));
                    break;
                case 47:
                    setFromCurrencyId(Long.parseLong(value));
                    break;
                case 48:
                    setFiscalYearId(Long.parseLong(value));
                    break;
                case 49:
                    setClearingHeaderId(Long.parseLong(value));
                    break;
                case 50:
                    setVersion(Long.parseLong(value));
                    break;
                case 51:
                    setIsOrderCost(Boolean.parseBoolean(value));
                    break;
                case 52:
                    setPrintFormatNumber(value);
                    break;
                case 53:
                    setPrintFormatId(Long.parseLong(value));
                    break;
                default:
                    break;
            }
        } catch (NumberFormatException e) {
            System.out.println("Lỗi khi chuyển đổi giá trị: " + value);
        }
    }
}

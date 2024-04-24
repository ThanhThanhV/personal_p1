package com.xdp.erp.accounting.request;

import com.xdp.erp.md.share.base.XDPBaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.Date;
import static com.xdp.erp.accounting.utils.ExcelCommon.parseStringToDate;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class FaTransHeaderReq extends XDPBaseDTO {
    private Long id;
    private Long periodId;
    private Long currencyId;
    private BigDecimal exchangeRate;
    private Integer transactionStage;
    private Long moduleId;
    private String description;
    private String documentNumber;
    private String referenceDocument;
    private Integer postingType;
    private Long editFromId;
    private Date docDate;
    private Date postingDate;
    private Long sobId;
    private Long transactionTypeId;
    private Integer funcType;
    private Long documentTypeId;
    private Long assetId;
    private Long assetGroupId;
    private Long newAssetGroupId;
    private Long salePersonId;
    private String approvedBy;
    private Date approvedDate;
    private Long fiscalYearId;
    private Long invoiceFormatId;
    private Integer cancelStatus;
    private Date startDeprDate;
    private Boolean positive;
    private BigDecimal debitAmount;

    public void Field(int index, String value) {
        try {
            switch (index) {
                case 0:
                    setId(Long.parseLong(value));
                    break;
                case 1:
                    setPeriodId(Long.parseLong(value));
                    break;
                case 2:
                    setCurrencyId(Long.parseLong(value));
                    break;
                case 3:
                    setExchangeRate(new BigDecimal(value));
                    break;
                case 4:
                    setTransactionStage(Integer.parseInt(value));
                    break;
                case 5:
                    setModuleId(Long.parseLong(value));
                    break;
                case 6:
                    setDescription(value);
                    break;
                case 7:
                    setDocumentNumber(value);
                    break;
                case 8:
                    setReferenceDocument(value);
                    break;
                case 9:
                    setPostingType(Integer.parseInt(value));
                    break;
                case 10:
                    setEditFromId(Long.parseLong(value));
                    break;
                case 11:
                    setDocDate(parseStringToDate(value));
                    break;
                case 12:
                    setPostingDate(parseStringToDate(value));
                    break;
                case 13:
                    setSobId(Long.parseLong(value));
                    break;
                case 14:
                    setTransactionTypeId(Long.parseLong(value));
                    break;
                case 15:
                    setFuncType(Integer.parseInt(value));
                    break;
                case 16:
                    setDocumentTypeId(Long.parseLong(value));
                    break;
                case 17:
                    setAssetId(Long.parseLong(value));
                    break;
                case 18:
                    setAssetGroupId(Long.parseLong(value));
                    break;
                case 19:
                    setNewAssetGroupId(Long.parseLong(value));
                    break;
                case 20:
                    setSalePersonId(Long.parseLong(value));
                    break;
                case 21:
                    setApprovedBy(value);
                    break;
                case 22:
                    setApprovedDate(parseStringToDate(value));
                    break;
                case 23:
                    setFiscalYearId(Long.parseLong(value));
                    break;
                case 24:
                    setInvoiceFormatId(Long.parseLong(value));
                    break;
                case 25:
                    setCancelStatus(Integer.parseInt(value));
                    break;
                case 26:
                    setStartDeprDate(parseStringToDate(value));
                    break;
                case 27:
                    setPositive(Boolean.parseBoolean(value));
                    break;
                case 28:
                    setDebitAmount(new BigDecimal(value));
                    break;
                default:
                    break;
            }
        } catch (NumberFormatException e) {
            System.out.println("Lỗi khi chuyển đổi giá trị: " + value);
        }
    }



}


package com.xdp.erp.accounting.request;

import com.xdp.erp.md.share.base.XDPBaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.Date;

import static com.xdp.erp.accounting.utils.ExcelCommon.parseLong;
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

    public void Field(String header, String value) {
        try {
            switch (header) {
                case "id":
                    setId(Long.parseLong(value));
                    break;
                case "periodId":
                    setPeriodId(Long.parseLong(value));
                    break;
                case "currencyId":
                    setCurrencyId(Long.parseLong(value));
                    break;
                case "exchangeRate":
                    setExchangeRate(new BigDecimal(value));
                    break;
                case "transactionStage":
                    setTransactionStage(Integer.parseInt(value));
                    break;
                case "moduleId":
                    setModuleId(Long.parseLong(value));
                    break;
                case "description":
                    setDescription(value);
                    break;
                case "documentNumber":
                    setDocumentNumber(value);
                    break;
                case "referenceDocument":
                    setReferenceDocument(value);
                    break;
                case "postingType":
                    setPostingType(Integer.parseInt(value));
                    break;
                case "editFromId":
                    setEditFromId(parseLong(value));
                    break;
                case "docDate":
                    setDocDate(parseStringToDate(value));
                    break;
                case "postingDate":
                    setPostingDate(parseStringToDate(value));
                    break;
                case "sobId":
                    setSobId(Long.parseLong(value));
                    break;
                case "transactionTypeId":
                    setTransactionTypeId(Long.parseLong(value));
                    break;
                case "funcType":
                    setFuncType(Integer.parseInt(value));
                    break;
                case "documentTypeId":
                    setDocumentTypeId(Long.parseLong(value));
                    break;
                case "assetId":
                    setAssetId(Long.parseLong(value));
                    break;
                case "assetGroupId":
                    setAssetGroupId(Long.parseLong(value));
                    break;
                case "newAssetGroupId":
                    setNewAssetGroupId(Long.parseLong(value));
                    break;
                case "salePersonId":
                    setSalePersonId(Long.parseLong(value));
                    break;
                case "approvedBy":
                    setApprovedBy(value);
                    break;
                case "approvedDate":
                    setApprovedDate(parseStringToDate(value));
                    break;
                case "fiscalYearId":
                    setFiscalYearId(Long.parseLong(value));
                    break;
                case "invoiceFormatId":
                    setInvoiceFormatId(Long.parseLong(value));
                    break;
                case "cancelStatus":
                    setCancelStatus(Integer.parseInt(value));
                    break;
                case "startDeprDate":
                    setStartDeprDate(parseStringToDate(value));
                    break;
                case "positive":
                    setPositive(Boolean.parseBoolean(value));
                    break;
                case "debitAmount":
                    setDebitAmount(new BigDecimal(value));
                    break;
                default:
                    break;
            }
        } catch (NumberFormatException e) {
            // Xử lý ngoại lệ
        }
    }




//    public void Field(int index, String value) {
//        try {
//            switch (index) {
//                case 0:
//                        setId(Long.parseLong(value));
//                    break;
//                case 1:
//                        setPeriodId(Long.parseLong(value));
//                    break;
//                case 2:
//                    setCurrencyId(Long.parseLong(value));
//                    break;
//                case 3:
//                    setExchangeRate(new BigDecimal(value));
//                    break;
//                case 4:
//                        setTransactionStage(Integer.parseInt(value));
//                    break;
//                case 5:
//                        setModuleId(Long.parseLong(value));
//                    break;
//                case 6:
//                    setDescription(value);
//                    break;
//                case 7:
//                        setPostingType(Integer.parseInt(value));
//                    break;
//                case 8:
//                        setDocDate(parseStringToDate(value));
//                    break;
//                case 9:
//                        setPostingDate(parseStringToDate(value));
//                    break;
//                case 10:
//                        setSobId(Long.parseLong(value));
//                    break;
//                case 11:
//                        setTransactionTypeId(Long.parseLong(value));
//                    break;
//                case 12:
//                        setFuncType(Integer.parseInt(value));
//                    break;
//                case 13:
//                        setDocumentTypeId(Long.parseLong(value));
//                    break;
//                case 14:
//                        setAssetId(Long.parseLong(value));
//                    break;
//                case 15:
//                    setInvoiceFormatId(Long.parseLong(value));
//                    break;
//                case 16:
//                    setCancelStatus(Integer.parseInt(value));
//                    break;
//                case 17:
//                    setStartDeprDate(parseStringToDate(value));
//                    break;
//                default:
//                    break;
//            }
//        } catch (NumberFormatException e) {
//        }
//    }



}


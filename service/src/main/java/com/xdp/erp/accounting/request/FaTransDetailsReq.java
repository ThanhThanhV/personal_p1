package com.xdp.erp.accounting.request;

import com.xdp.erp.md.share.base.XDPBaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import static com.xdp.erp.accounting.utils.ExcelCommon.parseStringToDate;
import java.math.BigDecimal;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class FaTransDetailsReq extends XDPBaseDTO {

    private Long id;

    private Long faTransHeaderId;

    private Long assetId;

    private Long accountId;

    private Integer recordType;

    private BigDecimal transactionAmount;

    private BigDecimal localAmount;

    private String description;

    private Boolean isAuto;

    private Integer indexItem;

    private Long segment01 = 0l;

    private Long segment02 = 0l;

    private Long segment03 = 0l;

    private Long segment04 = 0l;

    private Long segment05 = 0l;

    private Long segment06 = 0l;

    private Long segment07 = 0l;

    private Long segment08 = 0l;

    private Long segment09 = 0l;

    private Long segment10 = 0l;

    public void Field(String header, String value) {
        try {
            switch (header) {
                case "id":
                    setId(Long.parseLong(value));
                    break;
                case "faTransHeaderId":
                    setFaTransHeaderId(Long.parseLong(value));
                    break;
                case "assetId":
                    setAssetId(Long.parseLong(value));
                    break;
                case "accountId":
                    setAccountId(Long.parseLong(value));
                    break;
                case "recordType":
                    setRecordType(Integer.parseInt(value));
                    break;
                case "transactionAmount":
                    setTransactionAmount(new BigDecimal(value));
                    break;
                case "localAmount":
                    setLocalAmount(new BigDecimal(value));
                    break;
                case "description":
                    setDescription(value);
                    break;
                case "isAuto":
                    setIsAuto(Boolean.parseBoolean(value));
                    break;
                case "indexItem":
                    setIndexItem(Integer.parseInt(value));
                    break;
                case "segment01":
                    setSegment01(Long.parseLong(value));
                    break;
                case "segment02":
                    setSegment02(Long.parseLong(value));
                    break;
                case "segment03":
                    setSegment03(Long.parseLong(value));
                    break;
                case "segment04":
                    setSegment04(Long.parseLong(value));
                    break;
                case "segment05":
                    setSegment05(Long.parseLong(value));
                    break;
                case "segment06":
                    setSegment06(Long.parseLong(value));
                    break;
                case "segment07":
                    setSegment07(Long.parseLong(value));
                    break;
                case "segment08":
                    setSegment08(Long.parseLong(value));
                    break;
                case "segment9":
                    setSegment09(Long.parseLong(value));
                    break;
                case "segment10":
                    setSegment10(Long.parseLong(value));
                    break;
                default:
                    break;
            }
        } catch (NumberFormatException e) {
        }
    }

//    public void Field(int index, String value) {
//        try {
//            switch (index) {
//                case 0:
//                    setId(Long.parseLong(value));
//                    break;
//                case 1:
//                    setFaTransHeaderId(Long.parseLong(value));
//                    break;
//                case 2:
//                    setAccountId(Long.parseLong(value));
//                    break;
//                case 3:
//                    setRecordType(Integer.parseInt(value));
//                    break;
//                case 4:
//                    setTransactionAmount(new BigDecimal(value));
//                    break;
//                case 5:
//                    setLocalAmount(new BigDecimal(value));
//                    break;
//                case 6:
//                    setDescription(value);
//                    break;
//                case 7:
//                    setIsAuto(Boolean.parseBoolean(value));
//                    break;
//                case 8:
//                    setIndexItem(Integer.parseInt(value));
//                    break;
//                case 9:
//                    setSegment01(Long.parseLong(value));
//                    break;
//                case 10:
//                    setSegment02(Long.parseLong(value));
//                    break;
//                case 11:
//                    setSegment03(Long.parseLong(value));
//                    break;
//                case 12:
//                    setSegment04(Long.parseLong(value));
//                    break;
//                case 13:
//                    setSegment05(Long.parseLong(value));
//                    break;
//                case 14:
//                    setSegment06(Long.parseLong(value));
//                    break;
//                case 15:
//                    setSegment07(Long.parseLong(value));
//                    break;
//                case 16:
//                    setSegment08(Long.parseLong(value));
//                    break;
//                case 17:
//                    setSegment09(Long.parseLong(value));
//                    break;
//                case 18:
//                    setSegment10(Long.parseLong(value));
//                    break;
//                default:
//                    break;
//            }
//        } catch (NumberFormatException e) {
//        }
//    }

}

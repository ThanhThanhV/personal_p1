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

}

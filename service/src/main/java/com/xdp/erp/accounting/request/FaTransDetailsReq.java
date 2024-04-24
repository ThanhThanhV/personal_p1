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

    public void Field(int index, String value) {
        try {
            switch (index) {
                case 0:
                    setId(Long.parseLong(value));
                    break;
                case 1:
                    setFaTransHeaderId(Long.parseLong(value));
                    break;
                case 2:
                    setAssetId(Long.parseLong(value));
                    break;
                case 3:
                    setAccountId(Long.parseLong(value));
                    break;
                case 4:
                    setRecordType(Integer.parseInt(value));
                    break;
                case 5:
                    setTransactionAmount(new BigDecimal(value));
                    break;
                case 6:
                    setLocalAmount(new BigDecimal(value));
                    break;
                case 7:
                    setDescription(value);
                    break;
                case 8:
                    setIsAuto(Boolean.parseBoolean(value));
                    break;
                case 9:
                    setIndexItem(Integer.parseInt(value));
                    break;
                case 10:
                    setSegment01(Long.parseLong(value));
                    break;
                case 11:
                    setSegment02(Long.parseLong(value));
                    break;
                case 12:
                    setSegment03(Long.parseLong(value));
                    break;
                case 13:
                    setSegment04(Long.parseLong(value));
                    break;
                case 14:
                    setSegment05(Long.parseLong(value));
                    break;
                case 15:
                    setSegment06(Long.parseLong(value));
                    break;
                case 16:
                    setSegment07(Long.parseLong(value));
                    break;
                case 17:
                    setSegment08(Long.parseLong(value));
                    break;
                case 18:
                    setSegment09(Long.parseLong(value));
                    break;
                case 19:
                    setSegment10(Long.parseLong(value));
                    break;
                default:
                    break;
            }
        } catch (NumberFormatException e) {
            System.out.println("Lỗi khi chuyển đổi giá trị: " + value);
        }
    }

}

package com.xdp.erp.accounting.request;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;

import static com.xdp.erp.accounting.utils.ExcelCommon.parseLong;
import static com.xdp.erp.accounting.utils.ExcelCommon.parseStringToDate;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class AssetAccountingReq {
    private Long id;
    private Long assetId;
    private Integer assetStatus;
    private Instant startDeprDate;
    private Integer expiredUl;
    private BigDecimal initialValue;
    private BigDecimal currentValue;
    private BigDecimal accumulatedDepr;
    private Instant liquidatedDate;
    private Integer liquidateValue;
    private String liquidateReason;
    // Phương thức setField để thiết lập trường theo chỉ số và giá trị
    public void Field(int index, String value) {
        try {
            switch (index) {
                case 0:
                    setAssetId(parseLong(value));
                    break;
                case 1:
                    setAssetStatus(Integer.parseInt(value));
                    break;
                case 2:
                    setStartDeprDate(parseStringToDate(value));
                    break;
                case 3:
                    setExpiredUl(Integer.parseInt(value));
                    break;
                case 4:
                    setInitialValue(new BigDecimal(value));
                    break;
                case 5:
                    setCurrentValue(new BigDecimal(value));
                    break;
                case 6:
                    setAccumulatedDepr(new BigDecimal(value));
                    break;
                case 7:
                    setLiquidatedDate(parseStringToDate(value));
                    break;
                case 8:
                    setLiquidateValue(Integer.parseInt(value));
                    break;
                case 9:
                    setLiquidateReason(value);
                    break;
                default:
                    break;
            }
        } catch (NumberFormatException e) {
            System.out.println("Lỗi khi chuyển đổi giá trị: " + value);
        }
    }
}

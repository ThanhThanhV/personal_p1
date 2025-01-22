package com.xdp.erp.accounting.dto.Report;

import com.xdp.erp.md.share.dto.AssetDTO;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class FixedAssetsReportDTO {
    AssetDTO asset;
    BeginningBalance beginningBalance;//SỐ DƯ ĐẦU KỲ
    IncreaseDuringPeriod increaseDuringPeriod = new IncreaseDuringPeriod();//TĂNG TRONG KỲ
    DecreaseDuringPeriod decreaseDuringPeriod = new DecreaseDuringPeriod();//Giảm Trong Kỳ
    EndingBalance endingBalance;//SỐ DƯ CUỐI KỲ
    @Data
    /** SỐ DƯ ĐẦU KỲ */
    public static class BeginningBalance {

        /**
         * Nguyên giá của tài sản.
         */
        private BigDecimal cost;

        /**
         * Khấu hao của tài sản.
         */
        private BigDecimal depreciation;

        /**
         * Giá trị còn lại của tài sản.
         */
        private BigDecimal residualValue;
    }

    /**
     * TĂNG TRONG KỲ
     */
    @Data
    @Getter
    @Setter
    public static class IncreaseDuringPeriod {

        /**
         * Nguyên giá của tài sản trong kỳ.
         */
        private BigDecimal cost;

        /**
         * Khấu hao nhận về trong kỳ.
         */
        private BigDecimal depreciationReceived;

        /**
         * Tổng khấu hao của tài sản sau kỳ.
         */
        private BigDecimal totalDepreciation;
    }

    /**
     * Giảm Trong Kỳ
     */
    @Data
    public static class DecreaseDuringPeriod {

        /**
         * Nguyên giá của tài sản bị giảm trong kỳ.
         */
        private BigDecimal cost;

        /**
         * Khấu hao của tài sản bị giảm trong kỳ.
         */
        private BigDecimal depreciation;

        /**
         * Giá trị còn lại của tài sản bị giảm trong kỳ.
         */
        private BigDecimal remainingValue;
    }

    /**
     * SỐ DƯ CUỐI KỲ
     */
    @Data
    public static class EndingBalance {

        /**
         * Nguyên giá của tài sản.
         */
        private BigDecimal cost;

        /**
         * Khấu hao của tài sản.
         */
        private BigDecimal depreciation;

        /**
         * Giá trị còn lại của tài sản (GTCL).
         */
        private BigDecimal netValue;
    }
}

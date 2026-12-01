package com.xdp.erp.accounting.new_feature.model;

import com.xdp.erp.accounting.XDPBasePersistModel;
import com.xdp.lib.annotation.IdSnowflake;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;


@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "treasury_repayment_history")
@EqualsAndHashCode(callSuper = false)
public class TreasuryRepaymentHistory extends XDPBasePersistModel<Long> {

    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;

    /**
     * Hợp đồng / hồ sơ khoản vay
     */
    private Long profileId;

    /**
     * ID lịch sử thay đổi hợp đồng/lãi suất (nếu có)
     */
    private Long profileHistoryId;

    /**
     * Bản ghi trả nợ cũ
     */
    private Long oldRepaymentId;

    /**
     * Bản ghi trả nợ mới thay thế bản ghi cũ
     */
    private Long newRepaymentId;

    /**
     * Số thứ tự kỳ trả nợ
     */
    private Integer periodNo;

    /**
     * Ngày đến hạn cũ và mới
     */
    private Instant oldDueDate;

    private Instant newDueDate;

    /**
     * Tổng số tiền
     */
    private BigDecimal oldTotalAmount;

    private BigDecimal newTotalAmount;

    /**
     *  Gốc / lãi
     */
    private String type;

    /**
     * Thông tin chứng từ GL
     */
    private String oldDocumentNumber;

    private String reversalDocumentNumber;

    private String newDocumentNumber;

    /**
     * Lý do thay đổi
     */
    private String reason;

    private String createdBy;

    private Instant createdDate;
}
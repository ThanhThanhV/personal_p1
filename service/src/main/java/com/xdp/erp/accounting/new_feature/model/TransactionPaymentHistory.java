package com.xdp.erp.accounting.new_feature.model;

import com.xdp.erp.accounting.XDPBasePersistModel;
import com.xdp.lib.annotation.IdSnowflake;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "transaction_payment_history")
@EqualsAndHashCode(callSuper = false)
public class TransactionPaymentHistory extends XDPBasePersistModel<Long> {

    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;

    private Long treasuryProfileId;

    private Long treasuryTransactionId;

    private Long treasuryHeaderId;

    private Long contractId;

    private Integer transDocType; // 1:GD thanh toan, 2: GD giai ngan

    private Instant paymentDate;

    private BigDecimal amount;

    private String state; // DRAFT/ACTIVE

    private Long referenceId; // root cancel id

    public static TransactionPaymentHistory of (Long cid,
                                                String uid,
                                                Long treasuryProfileId,
                                                Long contractId,
                                                Long treasuryTransactionId,
                                                Long treasuryHeaderId,
                                                BigDecimal amount,
                                                Integer transDocType,
                                                Long referenceId,
                                                String state) {
        return TransactionPaymentHistory.builder()
                .treasuryProfileId(treasuryProfileId)
                .treasuryTransactionId(treasuryTransactionId)
                .contractId(contractId)
                .treasuryHeaderId(treasuryHeaderId)
                .paymentDate(Instant.now())
                .amount(amount)
                .transDocType(transDocType)
                .referenceId(referenceId)
                .companyId(cid)
                .createBy(uid)
                .state(state)
                .build();
    }

}

package com.xdp.erp.accounting.new_feature.model;

import com.xdp.erp.accounting.XDPBasePersistModel;
import com.xdp.erp.accounting.new_feature.dto.TreasuryTransactionDTO;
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

    private Long treasuryTransactionId;

    private Long treasuryPaymentId;

    private Instant paymentDate;

    private BigDecimal amount;

    public static TransactionPaymentHistory of (Long cid, String uid, TreasuryTransactionDTO transaction) {
        return TransactionPaymentHistory.builder()
                .treasuryTransactionId(transaction.getId())
                .treasuryPaymentId(transaction.getTreasuryPaymentId())
                .paymentDate(Instant.now())
                .amount(transaction.getPaidAmount())
                .companyId(cid)
                .createBy(uid)
                .build();
    }

}

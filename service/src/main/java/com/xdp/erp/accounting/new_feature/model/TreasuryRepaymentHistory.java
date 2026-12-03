package com.xdp.erp.accounting.new_feature.model;

import com.xdp.erp.accounting.XDPBasePersistModel;
import com.xdp.lib.annotation.IdSnowflake;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;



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

    private Long profileId;
    private Long profileHistoryId;
    private Long forecastId;

    private Long oldTransactionId;
    private Long cancelTransactionId;
    private Long newTransactionId;

    private Long oldHeaderId;
    private Long cancelHeaderId;

    private Long version;
}
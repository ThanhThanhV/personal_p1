package com.xdp.erp.accounting.new_feature.model;

import com.xdp.erp.accounting.XDPBasePersistModel;
import com.xdp.lib.annotation.IdSnowflake;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;



@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "treasury_profile_history")
@EqualsAndHashCode(callSuper = false)
public class TreasuryProfileHistory extends XDPBasePersistModel<Long> {
    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;

    private Long treasuryProfileId;

    @Column(columnDefinition = "jsonb")
    private String snapshotData;

    @Column(columnDefinition = "jsonb")
    private String changeData;

}

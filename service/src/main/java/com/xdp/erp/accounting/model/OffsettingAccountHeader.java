package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.share.dto.XDPBasePersistModel;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import com.xdp.lib.annotation.IdSnowflake;

import jakarta.persistence.*;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "offsetting_account_header")
@EqualsAndHashCode(callSuper = false)
public class OffsettingAccountHeader extends XDPBasePersistModel<Long> {
    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;
    @Column
    private Long transHeaderId;
    @Column
    private Integer offsetStatus;
}


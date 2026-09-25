package com.xdp.erp.accounting.new_feature.model;

import com.xdp.erp.accounting.new_feature.dto.EContractBalanceDTO;
import com.xdp.lib.annotation.IdSnowflake;
import com.xdp.lib.models.PersistableEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;

@Entity
@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class EContractBalance extends PersistableEntity<Long> {

    @Id
    @IdSnowflake
    private Long id;
    // id hop dong
    private Long contractId;
    // ma hop dong
    private String contractCode;
    // han muc hop dong
    private BigDecimal limitAmount;
    // han muc kha dung con lai
    private BigDecimal balance;

    public static EContractBalanceDTO toDTO(EContractBalance entity) {
        return EContractBalanceDTO.builder()
                .id(entity.getId())
                .contractId(entity.getContractId())
                .contractCode(entity.getContractCode())
                .limitAmount(entity.getLimitAmount())
                .balance(entity.getBalance())
                .build();
    }

}

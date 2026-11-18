package com.xdp.erp.accounting.new_feature.model;

import com.xdp.erp.accounting.new_feature.dto.EContractBalanceDTO;
import com.xdp.lib.annotation.IdSnowflake;
import com.xdp.lib.models.PersistableEntity;
import com.xdp.md.sdk.dto.erp.ErpContractDTO;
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
public class ErpContractBalance extends PersistableEntity<Long> {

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
    private Long companyId;

    public static ErpContractBalance of(Long cid, String uid, ErpContractDTO contractDTO) {
        return ErpContractBalance.builder()
                .contractId(contractDTO.getId())
                .contractCode(contractDTO.getName())
                .limitAmount(contractDTO.getLimitAmount())
                .balance(contractDTO.getLimitAmount())
                .companyId(cid)
                .createBy(uid)
                .build();
    }

    public static EContractBalanceDTO toDTO(ErpContractBalance erpContractBalance) {
        return EContractBalanceDTO.builder()
                .id(erpContractBalance.getId())
                .contractId(erpContractBalance.getContractId())
                .contractCode(erpContractBalance.getContractCode())
                .limitAmount(erpContractBalance.getLimitAmount())
                .balance(erpContractBalance.getBalance())
                .build();
    }
}

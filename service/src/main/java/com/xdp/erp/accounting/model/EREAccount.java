package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.dto.EREAccountDTO;
import com.xdp.erp.md.share.base.XDPBasePersistModel;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.GenericGenerator;

import jakarta.persistence.*;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
@Table(name = "ere_account")
public class EREAccount extends XDPBasePersistModel<Long> {
    @Id
    @GenericGenerator(name = "id", strategy = "com.xdp.lib.generator.SnowflakeId")
    @GeneratedValue(generator = "id")
    private Long id;

    @Column
    private Long accountingDeclarationId;

    @Column
    private Long accountId;

    public static EREAccount of(Long cid, String uid, EREAccountDTO request) {
        return EREAccount.builder()
                .accountingDeclarationId(request.getAccountingDeclarationId())
                .accountId(request.getAccountId())
                .build();
    }

    public static EREAccountDTO toDTO(EREAccount request) {
        return EREAccountDTO.builder()
                .createBy(request.getCreateBy())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .createDate(request.getCreateDate())
                .id(request.getId())
                .status(request.getStatus())

                .accountingDeclarationId(request.getAccountingDeclarationId())
                .accountId(request.getAccountId())

                .build();
    }

    public EREAccountDTO toDTO(){
        return toDTO(this);
    }

    public EREAccountDTO toAccountDTO(){
        return toDTO(this);
    }
}


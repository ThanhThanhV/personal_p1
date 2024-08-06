package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.dto.EREAccountingDeclarationDTO;
import com.xdp.erp.accounting.request.CreateEREAccountingDeclarationDTO;
import com.xdp.erp.md.share.base.XDPBasePersistModel;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.GenericGenerator;

import jakarta.persistence.*;
import java.util.List;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
@Table(name = "ere_accounting_declaration")

public class EREAccountingDeclaration extends XDPBasePersistModel<Long> {
    @Id
    @GenericGenerator(name = "id", strategy = "com.xdp.lib.generator.SnowflakeId")
    @GeneratedValue(generator = "id")
    @Column
    private Long id;
    @Column
    private String accDeclarationCode;
    @Column
    private String accDeclarationName;
    @Column
    private Long coaId;
    @Column
    private Long postingAccountId;
    @Column
    private Long reEvaluateAccountId;
    @Column
    private Long exchangeRateTypeId;
    @Column
    private String description;

    public static EREAccountingDeclaration of(Long cid, String uid, EREAccountingDeclarationDTO request) {
        return EREAccountingDeclaration.builder()
                .accDeclarationCode(request.getAccDeclarationCode())
                .accDeclarationName(request.getAccDeclarationName())
                .coaId(request.getCoaId())
                .postingAccountId(request.getPostingAccountId())
                .reEvaluateAccountId(request.getReEvaluateAccountId())
                .exchangeRateTypeId(request.getExchangeRateTypeId())
                .description(request.getDescription())

                .build();
    }

    public static EREAccountingDeclarationDTO toDTO(EREAccountingDeclaration request) {
        return EREAccountingDeclarationDTO.builder()
                .id(request.getId())
                .accDeclarationCode(request.getAccDeclarationCode())
                .accDeclarationName(request.getAccDeclarationName())
                .coaId(request.getCoaId())
                .postingAccountId(request.getPostingAccountId())
                .reEvaluateAccountId(request.getReEvaluateAccountId())
                .exchangeRateTypeId(request.getExchangeRateTypeId())
                .description(request.getDescription())
                .status(request.getStatus())
                .createBy(request.getCreateBy())
                .createDate(request.getCreateDate())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .build();
    }

    public static EREAccountingDeclarationDTO toDTOFromCreateAccountingDeclaration(CreateEREAccountingDeclarationDTO request) {
        return EREAccountingDeclarationDTO.builder()
                .accDeclarationCode(request.getAccDeclarationCode())
                .accDeclarationName(request.getAccDeclarationName())
                .coaId(request.getCoaId())
                .postingAccountId(request.getPostingAccountId())
                .reEvaluateAccountId(request.getReEvaluateAccountId())
                .exchangeRateTypeId(request.getExchangeRateTypeId())
                .description(request.getDescription())
                .build();
    }

    public EREAccountingDeclarationDTO toDTO(){
        return toDTO(this);
    }

}


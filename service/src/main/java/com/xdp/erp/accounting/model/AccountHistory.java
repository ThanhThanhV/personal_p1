package com.xdp.erp.accounting.model;

import com.xdp.erp.md.share.base.XDPBasePersistModel;
import com.xdp.erp.md.share.dto.AccountHistoryDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.GenericGenerator;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.Id;
import java.math.BigDecimal;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class AccountHistory extends XDPBasePersistModel<Long> {
    @Id
    @GenericGenerator(name = "id",strategy = "com.xdp.lib.generator.SnowflakeId")
    @GeneratedValue(generator = "id")
    private Long id;
    @Column
    private Long accountId;
    @Column
    private Long periodId;
    @Column
    private BigDecimal ptdCreditBalance;
    @Column
    private BigDecimal ptdDebitBalance;
    @Column
    private BigDecimal endBalance;
    @Column
    private BigDecimal debitAmount;
    @Column
    private BigDecimal  creditAmount;
    @Column
    private Long companyCodeId;
    @Column
    private Integer sequence;


    public static AccountHistory of(Long cid, String uid, AccountHistoryDTO request){
        return AccountHistory.builder()
                .id(request.getId())

                .creditAmount(request.getCreditAmount())
                .debitAmount(request.getDebitAmount())
                .accountId(request.getAccountId())
                .periodId(request.getPeriodId())
                .companyCodeId(request.getCompanyCodeId())
                .sequence(request.getSequence())
                .build();

    }

    public static AccountHistoryDTO toDTO(AccountHistory request){
        return AccountHistoryDTO.builder()
                .id(request.getId())
                .status(request.getStatus())
                .createBy(request.getCreateBy())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .createDate(request.getCreateDate())

                .accountId(request.getAccountId())
                .periodId(request.getPeriodId())
                .ptdCreditBalance(request.getPtdCreditBalance())
                .ptdDebitBalance(request.getPtdDebitBalance())
                .endBalance(request.getEndBalance())
                .debitAmount(request.getDebitAmount())
                .creditAmount(request.getDebitAmount())
                .companyCodeId(request.getCompanyCodeId())
                .sequence(request.getSequence())
                .build();
    }

    public AccountHistoryDTO toDTO(){
        return toDTO(this);
    }

}


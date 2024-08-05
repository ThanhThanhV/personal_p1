package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.dto.AccountCustomerHistoryDTO;
import com.xdp.erp.accounting.dto.AccountVendorHistoryDTO;
import com.xdp.erp.md.share.base.XDPBasePersistModel;
import com.xdp.erp.md.share.dto.AccountHistoryDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.GenericGenerator;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import java.math.BigDecimal;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class AccountVendorHistory extends XDPBasePersistModel<Long> {
    @Id
    @GenericGenerator(name = "id",strategy = "com.xdp.lib.generator.SnowflakeId")
    @GeneratedValue(generator = "id")
    private Long id;
    @Column
    private Long vendorId;
    @Column
    private Long accountId;
    @Column
    private Long periodId;
    @Column
    private BigDecimal openCreditBalance;
    @Column
    private BigDecimal openDebitBalance;
    @Column
    private BigDecimal endBalance;
    @Column
    private BigDecimal debitAmount;
    @Column
    private BigDecimal  creditAmount;

    public static AccountVendorHistory of(Long cid, String uid, AccountVendorHistoryDTO request){
        return AccountVendorHistory.builder()
                .id(request.getId())

                .creditAmount(request.getCreditAmount())
                .debitAmount(request.getDebitAmount())
                .accountId(request.getAccountId())
                .periodId(request.getPeriodId())
                .vendorId(request.getVendorId())
                .build();

    }

    public static AccountVendorHistoryDTO toDTO(AccountVendorHistory request){
        return AccountVendorHistoryDTO.builder()
                .id(request.getId())
                .status(request.getStatus())
                .createBy(request.getCreateBy())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .createDate(request.getCreateDate())

                .accountId(request.getAccountId())
                .periodId(request.getPeriodId())
                .openCreditBalance(request.getOpenCreditBalance())
                .openDebitBalance(request.getOpenDebitBalance())
                .endBalance(request.getEndBalance())
                .debitAmount(request.getDebitAmount())
                .creditAmount(request.getCreditAmount())
                .vendorId(request.getVendorId())
                .build();
    }

    public AccountVendorHistoryDTO toDTO(){
        return toDTO(this);
    }
}

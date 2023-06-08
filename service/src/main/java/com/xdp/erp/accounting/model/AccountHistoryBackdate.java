//package com.xdp.erp.accounting.model;
//
//import com.xdp.erp.md.share.base.XDPBasePersistModel;
//import com.xdp.erp.md.share.dto.AccountHistoryBackdateDTO;
//import com.xdp.erp.md.share.dto.AccountHistoryDTO;
//import lombok.AllArgsConstructor;
//import lombok.Data;
//import lombok.EqualsAndHashCode;
//import lombok.NoArgsConstructor;
//import lombok.experimental.SuperBuilder;
//import org.hibernate.annotations.GenericGenerator;
//
//import javax.persistence.Column;
//import javax.persistence.Entity;
//import javax.persistence.GeneratedValue;
//import javax.persistence.Id;
//import java.math.BigDecimal;
//
//@Entity
//@Data
//@SuperBuilder
//@AllArgsConstructor
//@NoArgsConstructor
//@EqualsAndHashCode(callSuper = false)
//public class AccountHistoryBackdate extends XDPBasePersistModel<Long> {
//    @Id
//    @GenericGenerator(name = "id", strategy = "com.xdp.lib.generator.SnowflakeId")
//    @GeneratedValue(generator = "id")
//    private Long id;
//    @Column
//    private Long accountId;
//    @Column
//    private Long periodId;
//    @Column
//    private BigDecimal debitAmount;
//    @Column
//    private BigDecimal creditAmount;
//
//
//    public static AccountHistoryBackdate of(Long cid, String uid, AccountHistoryBackdateDTO request) {
//        return AccountHistoryBackdate.builder()
//                .id(request.getId())
//                .creditAmount(request.getCreditAmount())
//                .debitAmount(request.getDebitAmount())
//                .accountId(request.getAccountId())
//                .periodId(request.getPeriodId())
//                .build();
//    }
//
//    public static AccountHistoryBackdateDTO toDTO(AccountHistoryBackdate request) {
//        return AccountHistoryBackdateDTO.builder()
//                .id(request.getId())
//                .status(request.getStatus())
//                .createBy(request.getCreateBy())
//                .updateBy(request.getUpdateBy())
//                .modifiedDate(request.getModifiedDate())
//                .createDate(request.getCreateDate())
//
//                .accountId(request.getAccountId())
//                .periodId(request.getPeriodId())
//                .debitAmount(request.getDebitAmount())
//                .creditAmount(request.getDebitAmount())
//                .build();
//    }
//
//    public AccountHistoryBackdateDTO toDTO() {
//        return toDTO(this);
//    }
//}

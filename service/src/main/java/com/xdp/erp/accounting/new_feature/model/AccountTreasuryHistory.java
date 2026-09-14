package com.xdp.erp.accounting.new_feature.model;

import com.xdp.erp.accounting.XDPBasePersistModel;
import com.xdp.erp.accounting.new_feature.dto.AccountTreasuryHistoryDTO;
import com.xdp.lib.annotation.IdSnowflake;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;

/**
 * Số dư Nợ/Có theo kỳ kế toán của một hồ sơ vay/tiền gửi (TreasuryProfile) trên một tài khoản tiền
 * (accountType = 4, vd 111/112...). Đóng vai trò tương tự {@code AccountVendorHistory}/
 * {@code AccountCustomerHistory} cho AP/AR: mỗi bản ghi là số dư đầu kỳ/cuối kỳ + phát sinh trong kỳ
 * của (treasuryProfileId, accountId) tại một periodId, dùng để trả lời nhanh "Số dư đầu kỳ"/"Số dư cuối
 * kỳ" cho báo cáo chi tiết thanh toán vay/tiền gửi mà không phải cộng dồn lại toàn bộ lịch sử giao dịch
 * mỗi lần chạy báo cáo.
 * <p>
 * Không nhầm với {@link TreasuryProfileHistory} (log audit snapshot/change của hồ sơ vay - jsonb).
 * <p>
 * vendorId/customerId chỉ có một trong hai được set, theo đúng quy tắc xác định đối tượng vay của
 * TreasuryProfile: treasuryType = 0 (đi vay) -> đối tượng là bên cho vay (lenderId), là vendor;
 * treasuryType = 1 (cho vay) -> đối tượng là bên đi vay (borrowerId), là customer. Xem
 * AccountTreasuryHistoryService#resolvePartner và cách làm hiện có ở TreasuryForecastService
 * (dòng ~891) khi set customerId/vendorId cho TreasuryTransaction.
 */
@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "account_treasury_history")
@EqualsAndHashCode(callSuper = false)
public class AccountTreasuryHistory extends XDPBasePersistModel<Long> {
    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;

    // Hồ sơ vay/tiền gửi (HSV)
    @Column
    private Long treasuryProfileId;

    // Đối tượng vay - chỉ một trong hai field dưới được set, xem resolvePartner()
    @Column
    private Long vendorId;
    @Column
    private Long customerId;

    // Tài khoản tiền (accountType = 4)
    @Column
    private Long accountId;

    // Kỳ kế toán
    @Column
    private Long periodId;

    @Column
    private BigDecimal openDebitBalance;
    @Column
    private BigDecimal openCreditBalance;

    // Phát sinh trong kỳ
    @Column
    private BigDecimal debitAmount;
    @Column
    private BigDecimal creditAmount;

    // Số dư cuối kỳ (có dấu: dương = dư Nợ, âm = dư Có), giống quy ước endBalance của AccountHistory/AccountVendorHistory
    @Column
    private BigDecimal endBalance;

    public static AccountTreasuryHistory of(Long cid, String uid, AccountTreasuryHistoryDTO dto) {
        return AccountTreasuryHistory.builder()
                .id(dto.getId())
                .treasuryProfileId(dto.getTreasuryProfileId())
                .vendorId(dto.getVendorId())
                .customerId(dto.getCustomerId())
                .accountId(dto.getAccountId())
                .periodId(dto.getPeriodId())
                .openDebitBalance(dto.getOpenDebitBalance())
                .openCreditBalance(dto.getOpenCreditBalance())
                .debitAmount(dto.getDebitAmount())
                .creditAmount(dto.getCreditAmount())
                .endBalance(dto.getEndBalance())
                .companyId(cid)
                .createBy(uid)
                .updateBy(uid)
                .build();
    }

    public static AccountTreasuryHistoryDTO toDTO(AccountTreasuryHistory entity) {
        if (entity == null) {
            return null;
        }
        return AccountTreasuryHistoryDTO.builder()
                .id(entity.getId())
                .status(entity.getStatus())
                .createBy(entity.getCreateBy())
                .updateBy(entity.getUpdateBy())
                .createDate(entity.getCreateDate())
                .modifiedDate(entity.getModifiedDate())

                .treasuryProfileId(entity.getTreasuryProfileId())
                .vendorId(entity.getVendorId())
                .customerId(entity.getCustomerId())
                .accountId(entity.getAccountId())
                .periodId(entity.getPeriodId())
                .openDebitBalance(entity.getOpenDebitBalance())
                .openCreditBalance(entity.getOpenCreditBalance())
                .debitAmount(entity.getDebitAmount())
                .creditAmount(entity.getCreditAmount())
                .endBalance(entity.getEndBalance())
                .build();
    }

    public AccountTreasuryHistoryDTO toDTO() {
        return toDTO(this);
    }
}

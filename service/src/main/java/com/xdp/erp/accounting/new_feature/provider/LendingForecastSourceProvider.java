package com.xdp.erp.accounting.new_feature.provider;

import com.xdp.erp.accounting.new_feature.repo.TreasuryForecastRepo;
import com.xdp.erp.accounting.new_feature.repo.TreasuryPaymentRepo;
import com.xdp.erp.accounting.new_feature.repo.TreasuryProfileRepo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Provider thu thập chứng từ dự báo dòng tiền từ nguồn LENDING (Cho vay).
 * Hỗ trợ cả 2 chiều dòng tiền:
 * - Inflow: Thu nợ gốc/lãi các khoản cho vay, lệnh thu nợ
 * - Outflow: Giải ngân vốn cho đối tác/khách hàng vay, lệnh chi giải ngân
 */
@Component
@Slf4j
public class LendingForecastSourceProvider extends TreasuryForecastSourceProvider {

    @Autowired
    public LendingForecastSourceProvider(TreasuryPaymentRepo treasuryPaymentRepo,
                                         @Autowired(required = false) TreasuryForecastRepo treasuryForecastRepo,
                                         @Autowired(required = false) TreasuryProfileRepo treasuryProfileRepo) {
        super(treasuryPaymentRepo, treasuryForecastRepo, treasuryProfileRepo);
    }

    public LendingForecastSourceProvider(TreasuryPaymentRepo treasuryPaymentRepo) {
        super(treasuryPaymentRepo);
    }

    @Override
    public String getSource() {
        return "LENDING";
    }

    @Override
    protected int getTargetTreasuryType() {
        return 1; // 1: Cho vay (LENDING)
    }
}

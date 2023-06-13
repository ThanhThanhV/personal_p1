package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.dto.AllocationPrepaymentPeriodDTO;
import com.xdp.erp.accounting.dto.PrePaymentSettingDTO;
import com.xdp.erp.accounting.model.PrePaymentSetting;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Date;
import java.util.List;

public interface PrePaymentSettingRepo extends JpaRepository<PrePaymentSetting, Long> {


    @Query(value = "select new com.xdp.erp.accounting.dto.PrePaymentSettingDTO(ps.id, p.id, p.prepaymentCode, p.prepaymentName," +
            "p.prepaymentAcct, ps.acctReceived, ps.amtReceived, ps.rateReceived) " +
            "from PrePaymentSetting ps inner join PrePayment p on ps.prepaymentId = p.id " +
            "and p.companyId = :cid and p.id = :prePaymentId")
    List<PrePaymentSettingDTO> findByPrePaymentId(Long prePaymentId);
}

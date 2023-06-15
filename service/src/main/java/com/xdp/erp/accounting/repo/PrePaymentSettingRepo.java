package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.dto.AllocationPrepaymentPeriodDTO;
import com.xdp.erp.accounting.dto.PrePaymentSettingDTO;
import com.xdp.erp.accounting.model.PrePaymentSetting;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Date;
import java.util.List;

public interface PrePaymentSettingRepo extends JpaRepository<PrePaymentSetting, Long> {

    @Query("select new com.xdp.erp.accounting.dto.PrePaymentSettingDTO(ps.id, p.id, p.prepaymentCode, p.prepaymentName," +
            "p.prepaymentAcct, ps.acctReceived, ps.amtReceived, ps.rateReceived, ps.daysAllotted) " +
            "from PrePayment p inner join PrePaymentSetting ps on p.id = ps.prepaymentId " +
            "WHERE p.companyId = :cid and p.allowStatus = 1 " +
            "and p.id not in (select ph.prepaymentId from PrePaymentHis ph where ph.prepaymentId = p.id and ph.periodId = :periodId) " +
            "and (DATE_PART('YEAR', CAST(p.startDate AS date)) < DATE_PART('YEAR', CAST(:date AS date)) " +
            "or (DATE_PART('YEAR', CAST(p.startDate AS date)) = DATE_PART('YEAR', CAST(:date AS date)) " +
            "and DATE_PART('MONTH', CAST(p.startDate AS date)) <= DATE_PART('MONTH', CAST(:date AS date)))) " +
            "and (DATE_PART('YEAR', CAST(p.endDate AS date)) > DATE_PART('YEAR', CAST(:date AS date)) " +
            "or (DATE_PART('YEAR', CAST(p.endDate AS date)) = DATE_PART('YEAR', CAST(:date AS date)) " +
            "and DATE_PART('MONTH', CAST(p.endDate AS date)) >= DATE_PART('MONTH', CAST(:date AS date))))")
    List<PrePaymentSettingDTO> findByDateBetweenStartAndEndDate(Long cid, Date date, Long periodId);

    @Query(value = "select ps from PrePaymentSetting ps where ps.prepaymentId = :prepaymentId")
    List<PrePaymentSetting> findAllByPrePaymentId(Long prepaymentId);
}

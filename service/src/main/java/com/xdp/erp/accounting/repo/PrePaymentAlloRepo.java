package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.PrePaymentAllo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

public interface PrePaymentAlloRepo extends JpaRepository<PrePaymentAllo, Long> {

    List<PrePaymentAllo> findByCompanyIdAndStatus(Long cid, Integer status);
    @Query(value = "select pa from PrePaymentAllo pa where pa.status = 1 and pa.prepaymentSettingId = :prePaymentSettingId")
    PrePaymentAllo findByPrepaymentSettingId(
            @Param("prePaymentSettingId") Long prePaymentSettingId
    );

    Optional<List<PrePaymentAllo>> findByPrepaymentSettingIdInAndStatus(
            List<Long> settingIds,
            Integer status
    );

    @Query(value = "select pa from PrePaymentAllo pa where pa.status = 1 and pa.id = :id and pa.companyId = :cid")
    Optional<PrePaymentAllo> findByIdAndCid(
            @Param("id") Long id,
            @Param("cid") Long cid
    );

    @Transactional
    @Modifying
    @Query(value = "update PrePaymentAllo ppa set ppa.status = :status where ppa.prepaymentSettingId in (:settingIds)")
    void updateStatusBySettingIds(
            @Param("settingIds") List<Long> settingIds,
            @Param("status") int status
    );
}

package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.PrePaymentSetting;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

public interface PrePaymentSettingRepo extends JpaRepository<PrePaymentSetting, Long> {

    @Query(value = "select ps from PrePaymentSetting ps where ps.status = 1 and ps.prepaymentId = :prepaymentId")
    List<PrePaymentSetting> findAllByPrePaymentId(
            @Param("prepaymentId") Long prepaymentId
    );

    @Query(value = "select ps from PrePaymentSetting ps where ps.status = 1" +
            " and ps.prepaymentId in :prepaymentIds and ps.companyId = :cid " +
            " and (ps.acctReceived in :acctReceivedIds or -1 in :acctReceivedIds) ")
    List<PrePaymentSetting> findAllByPrePaymentIdIn(
            @Param("prepaymentIds") List<Long> prepaymentId,
            @Param("cid") Long cid,
            @Param("acctReceivedIds") List<Long> acctReceivedIds
    );

    @Query("select ps from PrePaymentSetting ps where ps.status = 1 and ps.id = :id and ps.companyId = :cid")
    Optional<PrePaymentSetting> findByIdAndCid(
            @Param("id") Long id,
            @Param("cid")  Long cid
    );

    @Transactional
    @Modifying
    @Query(value = "update PrePaymentSetting ps set ps.status = :status where ps.id in (:ids)")
    void updateStatusByIds(
            @Param("ids") List<Long> ids,
            @Param("status") int status
    );
}

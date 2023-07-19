package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.dto.DocumentOffsettingDTO;
import com.xdp.erp.accounting.model.OffsettingAccountHeader;
import org.apache.kafka.common.quota.ClientQuotaAlteration;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Date;
import java.util.Optional;

public interface OffsettingHeaderRepo extends JpaRepository<OffsettingAccountHeader, Long> {

    Optional<OffsettingAccountHeader> findByCompanyIdAndTransHeaderIdAndStatusAndOffsetStatus(Long cid, Long transHeaderId, Integer status, Integer offsetStatus);

    @Query(value = "select " +
            "new com.xdp.erp.accounting.dto.DocumentOffsettingDTO(th.id, th.documentNumber, " +
            "th.fiscalYearId, th.documentTypeId, th.postingDate, th.periodId, th.createBy, oah.createBy, th.description," +
            "th.exchangeRateId, th.fromCurrencyId) " +
            "from GlTransHeader th left join OffsettingAccountHeader oah on th.id = oah.transHeaderId " +
            "where th.companyId = :cid and th.status = 1 " +
            "and th.transactionStage = :stage " +
            "and (coalesce(:offsetStatus, null) is null " +
            "or (:offsetStatus = 1 " +
            "and exists (select oah.id from OffsettingAccountHeader oah where oah.offsetStatus = 1 and oah.transHeaderId = th.id))" +
            "or (:offsetStatus = 0 " +
            "and not exists (select oah.id from OffsettingAccountHeader oah where oah.offsetStatus = 1 and oah.transHeaderId = th.id))) " +
            "and (coalesce(:documentTypeId, null) is null or th.documentTypeId = :documentTypeId)" +
            "and (coalesce(:createdBy, null) is null or th.createBy = :createdBy)" +
            "and (:key = '#' or lower(th.documentNumber) like lower(concat('%',:key,'%'))) " +
            "and (coalesce(:documentNumber, null) is null or th.documentNumber = :documentNumber) " +
            "and (coalesce(:fromDate, null) is null or th.postingDate >= :fromDate) " +
            "and (coalesce(:toDate, null) is null or th.postingDate <= :toDate)")
    Page<DocumentOffsettingDTO> getDocumentOffsetting(Long cid, String key,
                                                      Date fromDate, Date toDate,
                                                      Integer stage,
                                                      String documentNumber,
                                                      Long documentTypeId,
                                                      String createdBy,
                                                      Integer offsetStatus,
                                                      Pageable pageable);

    @Query(value = "select " +
            "new com.xdp.erp.accounting.dto.DocumentOffsettingDTO(th.id, th.documentNumber, " +
            "th.fiscalYearId, th.documentTypeId, th.postingDate, th.periodId, th.createBy, oah.createBy, th.description, " +
            " th.exchangeRateId, th.fromCurrencyId) " +
            "from GlTransHeader th left join OffsettingAccountHeader oah on th.id = oah.transHeaderId " +
            "where th.companyId = :cid and th.status = 1 and th.transactionStage = :stage " +
            "and th.id = :transHeaderId")
    DocumentOffsettingDTO getDocumentOffsettingDetail(Long cid, Long transHeaderId, Integer stage);

    @Query(value = "select case when count(oah) > 0 then true else false end from OffsettingAccountHeader oah " +
            "where oah.transHeaderId = :transHeaderId and oah.offsetStatus = :status")
    boolean existByTransHeaderIdAndOffsetStatus(Long transHeaderId, Integer status);

    @Query(value = "select oah from OffsettingAccountHeader oah " +
            "where oah.companyId = :cid and oah.offsetStatus = 1 and oah.transHeaderId = :transHeaderId")
    OffsettingAccountHeader findByCompanyIdAndTransHeaderId(Long cid, Long transHeaderId);
}

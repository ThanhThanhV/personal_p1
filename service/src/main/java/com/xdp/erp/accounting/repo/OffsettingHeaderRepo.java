package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.dto.DocumentOffsettingDTO;
import com.xdp.erp.accounting.model.OffsettingAccountHeader;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Date;

public interface OffsettingHeaderRepo extends JpaRepository<OffsettingAccountHeader, Long> {

    @Query(value = "select " +
            "new com.xdp.erp.accounting.dto.DocumentOffsettingDTO(oah.id, th.id, th.documentNumber, " +
            "th.fiscalYearId, th.documentTypeId, th.postingDate, th.periodId, th.createBy, th.description," +
            " (case when oah.offsetStatus is null then 0 else oah.offsetStatus end), th.exchangeRateId) " +
            "from GlTransHeader th left join OffsettingAccountHeader oah on oah.transHeaderId = th.id " +
            "where th.companyId = :cid and th.status = 1 " +
            "and th.transactionStage = :stage " +
            "and (oah.status is null or oah.status = 1) " +
            "and (coalesce(:documentTypeId, null) is null or th.documentTypeId = :documentTypeId)" +
            "and (coalesce(:offsetStatus, null) is null or coalesce(oah.offsetStatus, 0) = :offsetStatus)" +
            "and (coalesce(:createdBy, null) is null or th.createBy = :createdBy)" +
            "and (:key = '#' or lower(th.documentNumber) like lower(concat('%',:key,'%'))) " +
            "and (coalesce(:documentNumber, null) is null or th.documentNumber = :documentNumber) " +
            "and (coalesce(:fromDate, null) is null or th.postingDate >= :fromDate) " +
            "and (coalesce(:toDate, null) is null or th.postingDate <= :toDate)")
    Page<DocumentOffsettingDTO> viewDocumentOffsetting(Long cid, String key,
                                                       Date fromDate, Date toDate,
                                                       Integer stage,
                                                       String documentNumber,
                                                       Long documentTypeId,
                                                       Integer offsetStatus,
                                                       String createdBy,
                                                       Pageable pageable);
    @Query(value = "select " +
            "new com.xdp.erp.accounting.dto.DocumentOffsettingDTO(oah.id, th.id, th.documentNumber, " +
            "th.fiscalYearId, th.documentTypeId, th.postingDate, th.periodId, th.createBy, th.description, " +
            "(case when oah.offsetStatus is null then 0 else oah.offsetStatus end), th.exchangeRateId) " +
            "from GlTransHeader th left join OffsettingAccountHeader oah on oah.transHeaderId = th.id " +
            "where th.companyId = :cid and th.status = 1 and th.transactionStage = :stage " +
            "and th.id = :transHeaderId")
    DocumentOffsettingDTO getDocumentOffsettingDetail(Long cid, Long transHeaderId, Integer stage);

    @Query(value = "select case when count(oah) > 0 then true else false end from OffsettingAccountHeader oah " +
            "where oah.transHeaderId = :transHeaderId and oah.status = :status")
    boolean existByTransHeaderIdAndOffsetStatus(Long transHeaderId, Integer status);

    @Query(value = "select oah from OffsettingAccountHeader oah " +
            "where oah.companyId = :cid and oah.status = 1 and oah.transHeaderId = :transHeaderId")
    OffsettingAccountHeader findByCompanyIdAndTransHeaderId(Long cid, Long transHeaderId);
}

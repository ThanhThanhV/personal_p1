package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.dto.DocumentOffsettingDTO;
import com.xdp.erp.accounting.model.OffsettingAccountHeader;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface OffsettingHeaderRepo extends JpaRepository<OffsettingAccountHeader, Long> {

    Optional<OffsettingAccountHeader> findByCompanyIdAndTransHeaderIdAndStatusAndOffsetStatus(Long cid, Long transHeaderId, Integer status, Integer offsetStatus);

    @Query(value = "select " +
            "new com.xdp.erp.accounting.dto.DocumentOffsettingDTO(th.id, th.documentNumber, " +
            "th.fiscalYearId, th.documentTypeId, th.postingDate, th.periodId, th.description, " +
            "th.currencyId, th.currencyId, th.updateBy, th.modifiedDate, th.createBy, th.createDate, th.cancelStatus, " +
            "thp.documentNumber as editFromDocNumber, " +
            "thc.documentNumber as cancelFromDocNumber) " +
            "from GlTransHeader th " +
            "left join GlTransHeader thp on thp.id = th.editFromId and thp.status = 1 " +
            "left join GlTransHeader thc on thc.id = th.cancelFromId and thc.status = 1 " +
            "where th.companyId = :cid and th.status = 1 " +
            "and th.transactionStage = :stage " +
            "and (coalesce(:offsetStatus, null) is null " +
            "or (:offsetStatus = 1 " +
            "and exists (select oah.id from OffsettingAccountHeader oah where oah.offsetStatus = 1 and oah.transHeaderId = th.id))" +
            "or (:offsetStatus = 0 " +
            "and not exists (select oah.id from OffsettingAccountHeader oah where oah.offsetStatus = 1 and oah.transHeaderId = th.id))) " +
            "and (th.documentTypeId in (:documentTypeIdsToQuery) or 0 in (:documentTypeIdsToQuery)) " +
            "and (coalesce(:createdBy, null) is null or th.createBy = :createdBy)" +
            "and ((:key = '#' or lower(th.documentNumber) like lower(concat('%',:key,'%')))or:key = '#' " +
            "or lower(th.description) like lower(concat('%',:key,'%'))) " +
            "and (coalesce(:documentNumber, null) is null or th.documentNumber = :documentNumber) " +
            "and (cast(:fromDate as timestamp) is null or th.postingDate >= :fromDate) " +
            "and (cast(:toDate as timestamp) is null or th.postingDate <= :toDate) " +
            "order by th.createDate desc")
    Page<DocumentOffsettingDTO> getDocumentOffsetting(
            @Param("cid")  Long cid,
            @Param("key") String key,
            @Param("fromDate") Instant fromDate,
            @Param("toDate")  Instant toDate,
            @Param("stage") Integer stage,
            @Param("documentNumber") String documentNumber,
            @Param("documentTypeIdsToQuery" ) List<Long> documentTypeIdsToQuery,
            @Param("createdBy") String createdBy,
            @Param("offsetStatus") Integer offsetStatus,
            Pageable pageable
    );

    @Query(value = "select " +
            "new com.xdp.erp.accounting.dto.DocumentOffsettingDTO(th.id, th.documentNumber, " +
            "th.fiscalYearId, th.documentTypeId, th.postingDate, th.periodId, th.description, " +
            " th.currencyId, th.currencyId, th.updateBy, th.modifiedDate, th.createBy, th.createDate) " +
            "from GlTransHeader th " +
            "where th.companyId = :cid and th.status = 1 and th.transactionStage = :stage " +
            "and th.id = :transHeaderId")
    DocumentOffsettingDTO getDocumentOffsettingDetail(
            @Param("cid") Long cid,
            @Param("transHeaderId") Long transHeaderId,
            @Param("stage") Integer stage
    );

    @Query(value = "select case when count(oah) > 0 then true else false end from OffsettingAccountHeader oah " +
            "where oah.transHeaderId = :transHeaderId and oah.offsetStatus = :status")
    boolean existByTransHeaderIdAndOffsetStatus(
            @Param("transHeaderId") Long transHeaderId,
            @Param("status") Integer status);

    @Query(value = "select oah from OffsettingAccountHeader oah " +
            "where oah.companyId = :cid and oah.offsetStatus = 1 and oah.transHeaderId = :transHeaderId")
    OffsettingAccountHeader findByCompanyIdAndTransHeaderId(
            @Param("cid") Long cid,
            @Param("transHeaderId") Long transHeaderId
    );


    @Query(value = "select " +
            "new com.xdp.erp.accounting.dto.DocumentOffsettingDTO(th.id, th.documentNumber, " +
            "th.fiscalYearId, th.documentTypeId, th.postingDate, th.periodId, th.description," +
            "th.currencyId, th.currencyId, th.updateBy, th.modifiedDate, th.createBy, th.createDate) " +
            "from GlTransHeader th " +
            "where th.companyId = :cid and th.status = 1 " +
            "and   th.id in :ids order by th.documentNumber desc ")
    List<DocumentOffsettingDTO> findAllByIdsAndCompanyId(
            @Param("ids") List<Long> ids,
            @Param("cid") Long cid);

//    @Query(value = "select  * from erp_md_service.period p where p.company_id =:cid ",nativeQuery = true)
//    List<Map<String,Object>> findAllPeriodByCompanyId(@Param("cid") Long cid);
//
//    @Query(value = "select  * from erp_md_service.fiscal_year p where p.company_id =:cid ",nativeQuery = true)
//    List<Map<String,Object>>  findAllFiscalYearByCompanyId(@Param("cid") Long cid);
//
//    @Query(value = "select  * from erp_md_service.document_type p where p.company_id =:cid ",nativeQuery = true)
//    List<Map<String,Object>>  findAllDocumentTypeByCompanyId(@Param("cid") Long cid);
//
//    @Query(value = "select  * from erp_md_service.currency tt  where tt.company_id=:cid ",nativeQuery = true)
//    List<Map<String,Object>> findAllCurrencyByCompanyId(@Param("cid") Long cid);
}

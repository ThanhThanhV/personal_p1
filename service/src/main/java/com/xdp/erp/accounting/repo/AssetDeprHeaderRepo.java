package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.AssetDeprHeader;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface AssetDeprHeaderRepo extends BaseRepo<AssetDeprHeader, Long> {

    Optional<AssetDeprHeader> findByCompanyIdAndId(long cid, Long id);

    List<AssetDeprHeader> findByCompanyIdAndDocumentNumber(Long cid, String documentNumber);

    Optional<AssetDeprHeader> findByCompanyIdAndDocumentNumberAndStatus(Long cid, String documentNumber, Integer status);

//    @Query(value = " select ath.id as id " +
//            ", ath.status as status  " +
//            ", ath.createBy as createBy  " +
//            ", ath.updateBy as updateBy  " +
//            ", ath.modifiedDate as modifiedDate  " +
//            ", ath.createDate as createDate  " +
//            ", ath.docDate as docDate  " +
//            ", ath.postingDate as postingDate  " +
//            ", ath.periodId as periodId  " +
//            ", ath.fiscalYearId as fiscalYearId  " +
//            ", ath.documentNumber as documentNumber  " +
//            ", ath.description as description  " +
//            ", ath.deprType as deprType  " +
//            ", ath.method as method  " +
//            ", ath.sobId as sobId  " +
//            ", ath.documentTypeId as documentTypeId  " +
//            " from AssetDeprHeader ath " +
//            " where ath.status = 1 " +
//            " and ath.companyId = :companyId" +
//            " and (ath.transactionTypeId in (:transactionTypeIdsToQuery) or 0 in (:transactionTypeIdsToQuery)) " +
//            " and (ath.transactionStage in (:transactionStagesToQuery) or 0 in (:transactionStagesToQuery)) " +
//            " and ((COALESCE(:fromDocDate, '#') = '#') or (ath.docDate >= :fromDocDate))" +
//            " and ((COALESCE(:toDocDate, '#') = '#') or (ath.docDate < :toDocDate))" +
//            " and ((COALESCE(:fromPostingDate, '#') = '#') or (ath.postingDate >= :fromPostingDate))" +
//            " and ((COALESCE(:toPostingDate, '#') = '#') or (ath.postingDate < :toPostingDate))" +
//            " and (lower(concat(coalesce(ath.documentNumber,''), coalesce(ath.description,'')))" +
//            " like lower(concat('%',:search,'%')) or coalesce(:search, '#') = '#')"
//    )
//    Page<Map<String, Object>> search(
//            @Param("companyId") Long cid
//            , @Param("search") String search
//            , @Param("transactionTypeIdsToQuery") List<Long> transactionTypeIdsToQuery
//            , @Param("transactionStagesToQuery") List<Integer> transactionStagesToQuery
//            , @Param("fromDocDate") Date fromDocDate
//            , @Param("toDocDate") Date toDocDate
//            , @Param("fromPostingDate") Date fromPostingDate
//            , @Param("toPostingDate") Date toPostingDate
//            , Pageable pageable
//    );

}

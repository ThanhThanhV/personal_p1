package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.AssetDeprHeader;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.*; 
import java.time.*;
import java.util.*;

public interface AssetDeprHeaderRepo extends BaseRepo<AssetDeprHeader, Long> {

    Optional<AssetDeprHeader> findByCompanyIdAndId(Long cid, Long id);
    List<AssetDeprHeader> findByCompanyIdAndIdInAndPeriodIdAndStatus(Long cid, List<Long> id, Long periodId, Integer status);
    List<AssetDeprHeader> findByCompanyIdAndIdInAndStatus(Long cid, List<Long> id, Integer status);
    List<AssetDeprHeader> findByCompanyIdAndDocumentNumberIn(Long cid, List<String> documentNumbers);
    List<AssetDeprHeader> findByCompanyIdAndDocumentNumber(Long cid, String documentNumber);

    Optional<AssetDeprHeader> findByCompanyIdAndDocumentNumberAndStatus(Long cid, String documentNumber, Integer status);

    @Query(value = " select ath " +
            " from AssetDeprHeader ath " +
            " where ath.status = 1 " +
            " and ath.companyId = :companyId" +
            " and (0L = :fiscalYearId or ath.fiscalYearId = :fiscalYearId)" +
            " and (0L = :periodId or ath.periodId = :periodId)" +
            " and (0 = :deprType or ath.deprType = :deprType)" +
            " and (lower(concat(coalesce(ath.documentNumber,''),coalesce(ath.printFormatNumber,'') , coalesce(ath.description,'')))" +
            " like lower(concat('%',:search,'%')) or coalesce(:search, '#') = '#')"
    )
    Page<AssetDeprHeader> search(
            @Param("companyId") Long cid
            , @Param("search") String search
            , @Param("fiscalYearId") Long fiscalYearId
            , @Param("periodId") Long periodId
            , @Param("deprType") Integer deprType
            , Pageable pageable
    );

    @Query(value = "select g " +
            "from AssetDeprHeader g " +
            "where g.companyId = :cid and g.status = :status and g.cancelId = :cancelId"
    )
    AssetDeprHeader getByCancelFromIdAndTransactionStage(@Param("cid") Long cid,
                                                       @Param("status") Integer status,
                                                       @Param("cancelId") Long cancelId);

    List<AssetDeprHeader> findAllByCompanyIdAndStatusAndPeriodId(Long cid, Integer status, Long periodId);

    Optional<List<AssetDeprHeader>> findAllByCompanyIdAndPeriodIdAndStatus(Long cid, Long periodId, Integer status);

    @Query(value = "SELECT adh " +
            " FROM AssetDeprHeader adh " +
            " WHERE adh.companyId = :cid " +
            "   AND (adh.id IN :ids) " +
            "   AND adh.status = :status " +
            "   AND (adh.cancelStatus IS NULL OR adh.cancelStatus = 0) ")
    Optional<List<AssetDeprHeader>> getDataByCancelStatusApproved(@Param("cid") Long cid,
                                                                  @Param("ids") Set<Long> ids,
                                                                  @Param("status") Integer status);

    @Query("SELECT i FROM AssetDeprHeader i WHERE i.companyId = :cid AND i.cancelStatus = 0" +
            " AND i.deprType = :deprType AND i.documentNumber IN :documentNumbers")
    List<AssetDeprHeader> getListByDocumentNumbersAndDeprType(
            @Param("cid") Long cid,
            @Param("deprType") Integer deprType,
            @Param("documentNumbers") List<String> documentNumbers
    );
}

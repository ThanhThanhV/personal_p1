package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.dto.Report.ReportAssetDTO;
import com.xdp.erp.accounting.model.AssetAccounting;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface AssetAccountingRepo extends BaseRepo<AssetAccounting, Long> {
    Optional<AssetAccounting> findByCompanyIdAndAssetId(Long cid, Long assetId);

    Optional<AssetAccounting> findByCompanyIdAndId(Long cid, Long id);

    @Query("SELECT a FROM AssetAccounting a WHERE a.companyId = :cid AND a.status = :status " +
            "AND (a.assetStatus IN :assetStatus OR 0 IN :assetStatus) " +
            "AND (a.assetId IN :assetIds OR 0 IN :assetIds) " +
            "AND (cast(:startDeprDateFrom as timestamp) is null or a.startDeprDate >= :startDeprDateFrom) " +
            "AND (cast(:startDeprDateTo as timestamp) is null or a.startDeprDate <= :startDeprDateTo)")
    Page<AssetAccounting> search(@Param("cid") Long cid,
                                  @Param("status") Integer status,
                                  @Param("assetStatus") List<Integer> assetStatus,
                                  @Param("assetIds") List<Long> assetIds,
                                  @Param("startDeprDateFrom") Instant startDeprDateFrom,
                                  @Param("startDeprDateTo") Instant startDeprDateTo,
                                  Pageable pageable);

    List<AssetAccounting> findByCompanyIdAndAssetIdInAndStatus(Long cid, List<Long> assetIds, Integer status);

    List<AssetAccounting> findByCompanyIdAndAssetStatusInAndStatus(Long cid, List<Integer> assetStatus, Integer status);

    List<AssetAccounting> findByCompanyIdAndStatus(Long cid, Integer status);

    List<AssetAccounting> findByAssetIdInAndStatus(List<Long> assetIds, Integer status);

    @Query(value = " select " +
            " a.id as id," +
            " a.asset_code as assetCode," +
            " a.asset_name as assetName," +
            " a.depr_situation as deprSituation," +
            " ag.group_name as groupName," +
            " og.name as organizationName," +
            " asa.current_value as currentValue," +
            " asa.asset_status as assetStatus," +
            " a.useful_life as usefulLife," +
            " asa.expired_ul as expiredUl," +
            " asa.accumulated_depr as accumulatedDepr," +
            " CAST(string_agg(CAST(0 AS text), '') AS numeric(19,2)) as remainAmount, " +
            " a.quantity as quantity," +
            " asa.start_depr_date as startDeprDate," +
            " a.depr_method as deprMethod" +
            " from md_service.asset a " +
            " inner join md_service.erp_asset_group ag on a.asset_group_id = ag.id " +
            " inner join md_service.org og on a.organization_id = og.id " +
            " left join {h-schema}asset_accounting asa on a.id = asa.asset_id " +
            " where a.company_id = :companyId " +
            "  and ( a.asset_type in (:assetTypes) or 0 in (:assetTypes) ) " +
            "  and ( a.status = 1 )" +
            "  and (ag.id in (:groupIds) or 0 in (:groupIds)) " +
            " and (:deprSituation = a.depr_situation or :deprSituation is null) " +
            "  and (og.id in (:orgIds) or 0 in (:orgIds)) " +
            "  and (asa.asset_status in (:assetStatus) or 0 in (:assetStatus) )" +
            " and (lower(concat( coalesce(a.asset_name,''), coalesce(a.asset_code,''))) " +
            " like lower(concat( '%',coalesce(:search, ''),'%')) or coalesce(:search, '#') = '#') " +
            " group by a.id, a.asset_code, a.asset_name, ag.group_name, og.name, " +
            " asa.current_value, asa.asset_status, a.useful_life, asa.expired_ul, asa.accumulated_depr, a.quantity, asa.start_depr_date, a.depr_method", nativeQuery = true)
    Page<Map<String, Object>> getDataAsset(
            @Param("companyId") Long companyId,
            @Param("search") String search,
            @Param("groupIds") List<Long> groupIds,
            @Param("orgIds") List<Long> orgIds,
            @Param("assetStatus") List<Integer> assetStatus,
            @Param("assetTypes") List<Integer> assetTypes,
            Pageable pageable,
            @Param("deprSituation") Boolean deprSituation);

    @Query(value = "select a " +
            "from AssetAccounting a " +
            "where a.companyId = :cid " +
            "and a.startDeprDate < :toDate " +
            "and (a.liquidatedDate is null or a.liquidatedDate > :fromDate) " +
            "and a.assetId in :assetIds " +
            "and a.status = 1 ")
    List<AssetAccounting> getAssetAccountingForReportAllocation(@Param("cid") Long cid,
                                                                @Param("fromDate") Instant fromDate,
                                                                @Param("toDate") Instant toDate,
                                                                @Param("assetIds") List<Long> assetIds
    );

    List<AssetAccounting> findAllByCompanyIdAndAssetStatusIn(Long cid, List<Integer> status);

    @Query("SELECT DISTINCT a.companyId FROM AssetAccounting a " +
            "WHERE a.status = :status AND a.initialValue IS NULL")
    List<Long> findDistinctCompanyIdsWithNullInitialValue(@Param("status") Integer status);

    List<AssetAccounting> findByCompanyIdAndInitialValueIsNullAndStatus(Long cid, Integer status);
}
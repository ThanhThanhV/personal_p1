package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.AssetAccounting;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface AssetAccountingRepo extends BaseRepo<AssetAccounting, Long> {
    Optional<AssetAccounting> findByCompanyIdAndAssetId(Long cid, Long assetId);
    List<AssetAccounting> findByCompanyIdAndAssetIdInAndStatus(Long cid, List<Long> assetIds, Integer status);

    List<AssetAccounting> findByCompanyIdAndAssetStatusInAndStatus(Long cid, List<Integer> assetStatus, Integer status);

    @Query(value = " select a.id as id, " +
            "       a.asset_code as asset_code, " +
            "       a.asset_name as asset_name," +
            "       a.depr_method as depr_method,  " +
            "       ag.group_name as group_name, " +
            "       og.organization_name as organization_name, " +
            "       asa.current_value as current_value, " +
            "       asa.asset_status as asset_status," +
            "       a.useful_life as useful_life," +
            "       asa.expired_ul as expired_ul, " +
            "       a.quantity as quantity, " +
            "       asa.start_depr_date as start_depr_date " +
            " from erp_md_service.asset a " +
            "         inner join erp_md_service.asset_group ag on a.asset_group_id = ag.id " +
            "         inner join erp_md_service.organization og on a.organization_id = og.id " +
            "         left join erp_accounting_service.asset_accounting asa on a.id = asa.asset_id " +
            " where a.company_id = :companyId " +
            "  and ( a.asset_type = :assetType or :assetType = -1 ) " +
            "  and ( a.status = 1 )" +
            "  and (ag.id in (:groupIds) or 0 in (:groupIds)) " +
            "  and (og.id in (:orgIds) or 0 in (:orgIds)) " +
            "  and (asa.asset_status in (:assetStatus) or -1 in (:assetStatus) )" +
            " group by a.id, a.asset_code, a.asset_name, ag.group_name, og.organization_name, " +
            " asa.current_value, asa.asset_status, a.useful_life, asa.expired_ul,  a.quantity, asa.start_depr_date", nativeQuery = true)
    List<Map<String, Object>> getDataAsset(
            @Param("companyId") Long companyId,
            @Param("groupIds") List<Long> groupIds,
            @Param("orgIds") List<Long> orgIds,
            @Param("assetStatus") List<Integer> assetStatus,
            @Param("assetType") String assetType);
}
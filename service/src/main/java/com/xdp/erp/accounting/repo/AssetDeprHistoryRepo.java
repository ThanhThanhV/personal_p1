package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.AssetDeprHistory;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Map;

public interface AssetDeprHistoryRepo extends BaseRepo<AssetDeprHistory, Long> {

    List<AssetDeprHistory> findByCompanyIdAndAssetDeprHeaderId(Long cid, Long id);

    @Query(value = " select adh.id               as id, " +
            "       adh.asset_id         as asset_id, " +
            "       adh.accumulated_depr as accumulated_depr, " +
            "       p.period_number      as period, " +
            "       fy.fiscal_year       as year " +
            "from erp_accounting_service.asset_depr_history adh " +
            "         inner join erp_md_service.period p on adh.period_id = p.id " +
            "         inner join erp_md_service.fiscal_year fy on p.fiscal_year_id = fy.id " +
            "    and fy.fiscal_year = :year " +
            "where adh.company_id = :companyId " +
            "  and (adh.asset_id in (:assetIds) or 0 in (:assetIds)) " +
            "group by adh.id, adh.asset_id, adh.accumulated_depr, p.period_number, fy.fiscal_year ", nativeQuery = true)
    List<Map<String, Object>> getAssetDeprHistoriesByYear(
            @Param("companyId") Long companyId,
            @Param("assetIds") List<Long> assetIds,
            @Param("year") String year);

    List<AssetDeprHistory> findByCompanyIdAndAssetIdAndPeriodIdAndStatus(Long cid, Long id, Long periodId, Integer status);

}

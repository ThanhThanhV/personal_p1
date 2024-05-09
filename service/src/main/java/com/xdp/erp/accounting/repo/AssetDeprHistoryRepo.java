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

    @Query(value = "SELECT * \n" +
            "FROM erp_accounting_service.asset_depr_history a  \n" +
            "WHERE a.asset_id = :assetId \n" + // Sửa thành = :assetId thay vì := assetId
            "AND (SELECT b.period_number FROM erp_md_service.\"period\" b WHERE b.id = :prriodId ) < (\n" +
            "    SELECT MAX(d.period_number)  FROM erp_accounting_service.asset_depr_history c " +
            "    LEFT JOIN erp_md_service.\"period\" d ON c.period_id = d.id\n" +
            "    WHERE c.asset_id = :assetId AND d.id = :prriodId \n" +
            ")", nativeQuery = true)
    List<AssetDeprHistory> checkAssetIdAndPeriodId(@Param("assetId") Long assetId, @Param("prriodId") Long prriodId);
}

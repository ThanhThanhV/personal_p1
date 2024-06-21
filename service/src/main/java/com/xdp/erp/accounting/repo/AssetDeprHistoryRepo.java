package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.dto.AssetDeprHistoryDTO;
import com.xdp.erp.accounting.model.AssetDeprHistory;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Map;

public interface AssetDeprHistoryRepo extends BaseRepo<AssetDeprHistory, Long> {

    List<AssetDeprHistory> findByCompanyIdAndAssetDeprHeaderId(Long cid, Long id);


    List<AssetDeprHistory> findAllByCompanyIdAndStatusAndPeriodIdAndAssetId(Long cid, Integer status, Long periodId, Long assetId);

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

//    @Query(value ="SELECT a.*, b.period_number  \n" +
//            "FROM erp_accounting_service.asset_depr_history a \n" +
//            "LEFT JOIN erp_md_service.\"period\" b ON a.period_id = b.id \n" +
//            "WHERE a.asset_id =: assetId\n" +
//            "ORDER BY b.period_number DESC\n" +
//            "LIMIT 1;\n", nativeQuery = true)
//    List<AssetDeprHistory> checkAssetIdAndPeriodId2(@Param("assetId") Long assetId);


    @Query(value = "SELECT b.period_number " +
            "FROM erp_accounting_service.asset_depr_history a " +
            "LEFT JOIN erp_md_service.period b ON a.period_id = b.id " +
            "WHERE a.asset_id = :assetId " +
            "ORDER BY b.period_number DESC " ,   nativeQuery = true      )
    List<Integer> findMaxPeriodNumberByAssetId(@Param("assetId") Long assetId);


    @Query(value = "SELECT a.period_number  \n" +
            "FROM erp_md_service.period a \n" +
            "WHERE a.id =:prriodId ", nativeQuery = true)
    Integer findPeriodNumberById(@Param("prriodId") Long prriodId);

    @Query(value = "select new com.xdp.erp.accounting.dto.AssetDeprHistoryDTO(a.assetId,sum(a.deprAmount)) " +
            "from AssetDeprHistory a " +
            "where a.companyId = :cid " +
            "and a.assetId in :assetIds " +
            "group by a.assetId")
    List<AssetDeprHistoryDTO> getAssetDeprByListAssets(@Param("cid")Long cid, @Param("assetIds")List<Long> assetIds);
}

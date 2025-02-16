package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.dto.AssetDeprHistoryDTO;
import com.xdp.erp.accounting.model.AssetDeprHistory;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.domain.Pageable;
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
    List<AssetDeprHistory> findByCompanyIdAndAssetIdInAndPeriodIdInAndStatus(Long cid, List<Long> ids, List<Long> periodIds, Integer status);

    @Query(value = "SELECT a.period_number as period_number, fy.fiscal_year as fiscal_year " +
            "FROM erp_md_service.period a " +
            "LEFT JOIN erp_md_service.fiscal_year fy ON a.fiscal_year_id = fy.id " +
            "WHERE a.id = :prriodId and a.company_id=:cid and a.status=:status", nativeQuery = true)
    Map<String, Integer> findPeriodNumberByIdAndCompanyIdAndStatus( @Param("prriodId") Long prriodId, @Param("cid")Long cid ,@Param("status") int entityActive);

    @Query(value = "SELECT b.period_number as period_number, fy.fiscal_year as fiscal_year " +
            "FROM erp_accounting_service.asset_depr_history a " +
            "LEFT JOIN erp_md_service.period b ON a.period_id = b.id " +
            "LEFT JOIN erp_md_service.fiscal_year fy ON b.fiscal_year_id = fy.id " +
            "WHERE a.asset_id = :assetId and a.company_id=:cid and a.status=:status", nativeQuery = true)
    List<Map<String, Integer>> findPeriodNumberByAssetIdAndCompanyIdAndStatus( @Param("assetId") Long assetId,@Param("cid")Long cid ,@Param("status") int entityActive);


    @Query(value = "select new com.xdp.erp.accounting.dto.AssetDeprHistoryDTO(a.assetId,sum(a.deprAmount)) " +
            "from AssetDeprHistory a " +
            "where a.companyId = :cid " +
            "and a.assetId in :assetIds " +
            "group by a.assetId")
    List<AssetDeprHistoryDTO> getAssetDeprByListAssets(@Param("cid")Long cid, @Param("assetIds")List<Long> assetIds);


    /**
     * Lấy danh sách AssetDeprHistory theo công ty và danh sách kỳ hạn thanh toán theo năm tài chính
     *
     * @param cid       Id của công ty
     * @param periodIds Danh sách Id các kỳ hạn thanh toán
     * @return list
     */
    @Query("select adh from AssetDeprHistory adh where adh.companyId = :cid and adh.periodId in :periodIds")
    List<AssetDeprHistory> getAssetDeprHistoryByPeriodId(@Param("cid")Long cid, @Param("periodIds")List<Long> periodIds);

    List<AssetDeprHistory> findAllByCompanyIdAndStatus(Long cid, Integer status);
}

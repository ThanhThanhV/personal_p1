package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.dto.AssetDeprDetailDTO;
import com.xdp.erp.accounting.model.AssetDeprDetail;
import com.xdp.erp.accounting.model.AssetDeprHeader;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface AssetDeprDetailRepo extends BaseRepo<AssetDeprDetail, Long> {

    Optional<AssetDeprDetail> findByCompanyIdAndId(long cid, Long id);
    List<AssetDeprDetail> findByCompanyIdAndAssetIdAndStatus(Long cid, Long id, Integer status);
    List<AssetDeprDetail> findByCompanyIdAndAssetDeprHeaderIdAndStatus(Long cid, Long id, Integer status);
    List<AssetDeprDetail> findByCompanyIdAndAssetDeprHeaderIdInAndStatus(Long cid, List<Long> ids, Integer status);
    List<AssetDeprDetail> findByCompanyIdAndAssetIdInAndStatus(Long cid, List<Long> ids, Integer status);


    @Query("select ad from AssetDeprDetail ad inner join " +
            "AssetDeprHeader a on a.id = ad.assetDeprHeaderId and " +
            "a.status = 1 and a.companyId = :cid and " +
            "ad.companyId = :cid and " +
            "ad.assetId = :id and " +
            "a.periodId = :periodId")
    List<AssetDeprDetail> getAllByCompanyIdInPeriodId(
            @Param("cid") Long cid,
            @Param("id") Long id,
            @Param("periodId")  Long periodId
    );

    @Query("select ad from AssetDeprDetail ad inner join " +
            "AssetDeprHeader a on a.id = ad.assetDeprHeaderId and " +
            "a.status = 1 and a.companyId = :cid and " +
            "ad.companyId = :cid and " +
            "a.cancelStatus = :cancelStatus and " +
            "a.periodId = :periodId")
    List<AssetDeprDetail> getByCompanyIdInPeriodId(
            @Param("cid") Long cid,
            @Param("periodId")  Long periodId,
            @Param("cancelStatus") Integer CancelStatus
    );

    @Query("select ad from AssetDeprDetail ad inner join " +
            "AssetDeprHeader a on a.id = ad.assetDeprHeaderId and " +
            "a.status = 1 and a.companyId = :cid and " +
            "ad.companyId = :cid and " +
            "a.cancelStatus = :cancelStatus and " +
            "a.periodId in :periodId")
    List<AssetDeprDetail> getByCompanyIdAndPeriodIdIn(
            @Param("cid") Long cid,
            @Param("periodId") List<Long> periodIds,
            @Param("cancelStatus") Integer CancelStatus
    );

    @Query("select ad from AssetDeprDetail ad " +
            "where ad.status = 1 " +
            "and ad.companyId = :cid " +
            "and ad.assetId = :id ")
    List<AssetDeprDetail> getAllById(
            @Param("cid") Long cid,
            @Param("id") Long id
    );

    @Query("select new com.xdp.erp.accounting.dto.AssetDeprDetailDTO(a.assetId,sum(a.deprAmount),to_char(ah.postingDate,'MM/YYYY') as postingDateFormat,date_trunc('month',ah.postingDate) as postingDateTrunc ) " +
            "from AssetDeprDetail a " +
            "inner join AssetDeprHeader ah on ah.id = a.assetDeprHeaderId " +
            "where a.companyId = :cid and ah.companyId = :cid " +
            "and a.status = 1 and ah.status = 1 " +
            "and a.assetId in :assetIds " +
            "and ah.postingDate <= :toDate " +
            "group by a.assetId,postingDateFormat,postingDateTrunc ")
    List<AssetDeprDetailDTO> getAssetToDate(@Param("cid") Long cid
            ,@Param("toDate") Instant toDate
            ,@Param("assetIds")List<Long> assetIds
    );

    @Query(value = "select sum(add.deprAmount) as total, to_char(adh.postingDate,'YYYY') as year " +
            "from AssetDeprDetail add " +
            "inner join AssetDeprHeader adh on adh.id = add.assetDeprHeaderId " +
            "where add.assetId = :assetId and add.companyId = :cid and adh.companyId = :cid " +
            "group by year " +
            "order by year ")
    List<Map<String,Object>> getSumDeprForYearByAssetId(@Param("cid")Long cid,@Param("assetId")Long assetId);

    @Query(value = "select count(ad1.id) " +
            "from AssetDeprDetail ad1 " +
            "inner join AssetDeprDetail ad2 " +
            "on ad1.assetId = ad2.assetId " +
            "where ad1.assetDeprHeaderId = :headerId1 " +
            "and ad2.assetDeprHeaderId in :headerIds ")
    Integer countMatchingAssets(@Param("headerId1") Long headerId1, @Param("headerIds") List<Long> headerIds);


    @Query(value = "select ad2 " +
            "from AssetDeprDetail ad1 " +
            "inner join AssetDeprDetail ad2 " +
            "on ad1.assetId = ad2.assetId " +
            "where ad1.assetDeprHeaderId = :headerId1 " +
            "and ad2.assetDeprHeaderId in :headerIds ")
    List<AssetDeprDetail> matchingAssets(@Param("headerId1") Long headerId1, @Param("headerIds") List<Long> headerIds);

//    @Query("SELECT COUNT(a.id) FROM " +
//            "(SELECT ad FROM AssetDeprDetail ad WHERE ad.assetDeprHeaderId = :headerId1) a " +
//            "INNER JOIN " +
//            "(SELECT ad FROM AssetDeprDetail ad WHERE ad.assetDeprHeaderId IN :headerIds) b " +
//            "ON a.assetId = b.assetId")
//    Integer countMatchingAssets(@Param("headerId1") Long headerId1, @Param("headerIds") List<Long> headerIds);
}

package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.AssetDeprDetail;
import com.xdp.erp.accounting.model.AssetDeprHeader;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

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
            "a.periodId = :periodId")
    List<AssetDeprDetail> getByCompanyIdInPeriodId(
            @Param("cid") Long cid,
            @Param("periodId")  Long periodId
    );

    @Query("select ad from AssetDeprDetail ad " +
            "where ad.status = 1 " +
            "and ad.companyId = :cid " +
            "and ad.assetId = :id ")
    List<AssetDeprDetail> getAllById(
            @Param("cid") Long cid,
            @Param("id") Long id
    );



}

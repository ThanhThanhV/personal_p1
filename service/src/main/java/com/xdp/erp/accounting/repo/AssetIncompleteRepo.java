package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.AssetIncomplete;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AssetIncompleteRepo extends BaseRepo<AssetIncomplete, Long> {
    @Query(value = "SELECT a FROM AssetIncomplete a " +
            "WHERE a.assetId = :assetId " +
            "AND a.companyId = :cid")
    Optional<AssetIncomplete> findByAssetIdAndCompanyId(@Param("assetId") String assetId, @Param("cid") Long cid);

    @Query(value = "SELECT a FROM AssetIncomplete a " +
            "WHERE a.id = :id " +
            "AND a.companyId = :cid")
    Optional<AssetIncomplete> findByIdAndCompanyId(@Param("id") Long id, @Param("cid") Long cid);

    @Query(value = "SELECT a FROM AssetIncomplete a " +
            "WHERE a.companyId = :cid " +
            "AND ( a.assetId in (:assetId) or coalesce(:assetId, '') = '') " +
            "AND ( a.assetName in (:assetName) or coalesce(:assetName, '') = '') " +
            "AND ( a.businessId in (:businessId) or coalesce(:businessId, '#') = '#') " +
            "AND ( a.departmentId in (:departmentId) or coalesce(:departmentId, '#') = '#') ")
    List<AssetIncomplete> filter(@Param("cid") Long cid,
                                   @Param("assetId") List<String> assetId,
                                   @Param("assetName") List<String> assetName,
                                   @Param("businessId") List<Long> businessId,
                                   @Param("departmentId") List<Long> departmentId);
}

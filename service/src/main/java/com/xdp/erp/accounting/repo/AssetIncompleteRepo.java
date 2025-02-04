package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.AssetIncomplete;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface AssetIncompleteRepo extends BaseRepo<AssetIncomplete, Long> {
    @Query(value = "SELECT a FROM AssetIncomplete a " +
            "WHERE a.companyId = :cid " +
            "AND a.assetId = :assetId " +
            "AND a.assetName = :assetName " +
            "AND a.businessId = :businessId " +
            "AND a.departmentId = :departmentId")
    List<AssetIncomplete> findByAssetIdAndNameAndBusinessIdAndDepartId(@Param("cid") Long cid,
                                                                       @Param("assetId") Long assetId,
                                                                       @Param("assetName") String assetName,
                                                                       @Param("businessId") Long businessId,
                                                                       @Param("departmentId") Long departmentId);
}

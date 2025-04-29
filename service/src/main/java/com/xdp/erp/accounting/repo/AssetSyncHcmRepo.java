package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.AssetSyncHcm;
import com.xdp.lib.repo.BaseRepo;
import org.apache.ibatis.annotations.Param;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AssetSyncHcmRepo extends BaseRepo<AssetSyncHcm, Long> {

    @Query(value = "select pr " +
            "from AssetSyncHcm as pr " +
            "where pr.companyId = :companyId " +
            "  and pr.status = 1 " +
            "  and (" +
            "  (lower(pr.assetCode) like concat('%', lower(:search), '%') or COALESCE(:search, '#') = '#') " +
            "  or (lower(pr.assetName) like concat('%', lower(:search), '%') or COALESCE(:search, '#') = '#') " +
            "  ) " +
            " order by pr.createDate desc")
    Page<AssetSyncHcm> search(
            @Param("companyId") Long companyId,
            @Param("search") String search,
            Pageable pageable);
}

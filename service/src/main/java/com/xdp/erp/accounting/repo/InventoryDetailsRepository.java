package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.InventoryDetails;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

@Repository
public interface InventoryDetailsRepository extends BaseRepo<InventoryDetails, Long> {
    List<InventoryDetails> findAllByInventoryIdAndCompanyIdAndStatus(Long inventoryId, Long cid, Integer status);

    @Query(value = "select bpv " +
            "from InventoryDetails bpv " +
            "where bpv.companyId = :companyId " +
            "and ( bpv.organizationId in (:organizationId) or coalesce(:organizationId, '#') = '#') " +
            "and ( bpv.companyCodeId in (:companyCodeId) or coalesce(:companyCodeId, '#') = '#') " +
            "and ( bpv.managermentId in (:managementId) or coalesce(:managementId, '#') = '#') " +
            "and (bpv.inventoryId = :inventoryId)")
    List<InventoryDetails> filter(
            @Param("organizationId") List<Long> organizationId,
            @Param("companyCodeId") List<Long> companyCodeId,
            @Param("managementId") List<Long> managementId,
            @Param("companyId") Long companyId,
            @Param("inventoryId") Long inventoryId
            );
}

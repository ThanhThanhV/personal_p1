package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.Inventory;
import com.xdp.erp.accounting.model.InventoryDetails;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface InventoryRepository extends BaseRepo<Inventory, Long> {
    Optional<Inventory> findByNameAndCompanyId(String name, Long companyId);
    Optional<Inventory> findByCompanyIdAndId(Long cid, Long id);

    @Query(value = "select ac" +
            " from Inventory ac" +
            " where ac.companyId = :companyId and ac.status = :status " +
            "  and (" +
            "  (lower(ac.name) like concat('%', lower(:search), '%') or COALESCE(:search, '#') = '#') " +
            "  ) " +
            " and ( ac.inventoryPeriod >= :inventoryPeriod or (coalesce(:inventoryPeriod, ac.inventoryPeriod) = ac.inventoryPeriod) ) " )
    Page<Inventory> filter(
            @Param("companyId") Long companyId,
            @Param("search") String search,
            @Param("inventoryPeriod") Instant inventoryPeriod,
            @Param("status") Integer status,
            Pageable pageable
    );


    @Query(value = "select ac " +
            "from InventoryDetails ac " +
            "where ac.companyId = :companyId " +
            "and (:organizationId IS NULL OR ac.organizationId IN (:organizationId)) " +
            "and (:companyCodeId IS NULL OR ac.companyCodeId IN (:companyCodeId)) " +
            "and (:managermentId IS NULL OR ac.managermentId IN (:managermentId))")
    Page<InventoryDetails> filterInventoryDetail(
            @Param("companyId") Long companyId,
            @Param("organizationId") List<Long> organizationId,
            @Param("companyCodeId") List<Long> companyCodeId,
            @Param("managermentId") List<Long> managermentId,
            Pageable pageable
    );

    List<Inventory> findAllByCompanyIdAndStatus(Long cid, Integer status);

    List<Inventory> findAllByIdInAndCompanyId(List<Long> ids, Long cid);

}

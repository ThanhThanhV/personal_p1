package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.Inventory;
import com.xdp.erp.accounting.model.InventoryDetails;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Date;
import java.util.List;
import java.util.Optional;

@Repository
public interface InventoryRepository extends BaseRepo<Inventory, Long> {
    Optional<Inventory> findByNameAndCompanyId(String name, Long companyId);
    Optional<Inventory> findByCompanyIdAndId(Long cid, Long id);

    @Query(value = "select ac" +
            " from Inventory ac" +
            " where ac.companyId = :companyId " +
            " and (lower(ac.name) like lower(concat('%', :search, '%')) or :search is null)" +
            " and (ac.inventoryPeriod = :inventoryPeriod or :inventoryPeriod is null)")
    Page<Inventory> filter(
            @Param("companyId") Long companyId,
            @Param("search") String search,
            @Param("inventoryPeriod") Date inventoryPeriod,
            Pageable pageable
    );


    @Query(value = "select ac" +
            " from InventoryDetails ac" +
            " where ac.companyId = :companyId " +
            "  and (ac.organizationId in (:organizationId) or COALESCE(:organizationId, '#') = '#') " +
            "  and (ac.companyCodeId in (:companyCodeId) or COALESCE(:companyCodeId, '#') = '#') " +
            "  and (ac.managermentId in (:managermentId) or COALESCE(:managermentId, '#') = '#') ")
    Page<InventoryDetails> filterInventoryDetail(
            @Param("companyId") Long companyId,
            @Param("search") String search,
            @Param("organizationId") List<Long> organizationId,
            @Param("companyCodeId") List<Long> companyCodeId,
            @Param("managermentId") List<Long> managermentId,
            Pageable pageable
    );
}

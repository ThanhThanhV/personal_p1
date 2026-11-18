package com.xdp.erp.accounting.new_feature.repo;

import com.xdp.erp.accounting.new_feature.model.ErpContract;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ErpContractRepo extends BaseRepo<ErpContract, Long> {
    ErpContract findByCompanyIdAndId(Long companyId, Long id);

    List<ErpContract> findByCompanyIdAndName(Long companyId, String name);

    @Query("SELECT i FROM ErpContract i" +
            "    WHERE i.companyId = :companyId " +
            "       AND (-1 = :status OR i.status = :status)  " +
            "    ORDER BY i.createDate DESC ")
    List<ErpContract> findByCompanyId(Long companyId, Integer status);

    @Query("SELECT ct FROM ErpContract ct " +
            "WHERE ct.companyId = :companyId " +
            "AND ct.status = 1 " +
            "AND EXTRACT(YEAR FROM ct.createDate) < EXTRACT(YEAR FROM CURRENT_DATE) " +
            "ORDER BY ct.createDate DESC")
    List<ErpContract> findPreviousContracts(Long companyId);

    @Query(value = "Select ct from ErpContract ct " +
            "Where ct.companyId in :companyId " +
            "And (LOWER(CONCAT(COALESCE(ct.name, ''), COALESCE(ct.name, ''))) " +
            "LIKE CONCAT('%', LOWER(:keyword), '%') OR :keyword = '#') " +
            "AND (-1 = :status OR ct.status = :status) " +
            "ORDER BY ct.createDate DESC")
    Page<ErpContract> getAllByCompanyId(
            @Param("companyId") Long companyId,
            @Param("keyword") String keyword,
            @Param("status") Integer status,
            Pageable pageable);

    @Modifying
    @Query("UPDATE ErpContract ct " +
            "SET ct.status = 0 " +
            "WHERE ct.id = :id " +
            "AND ct.companyId = :companyId")
    int updateStatusToDeleted(
            @Param("id") Long id,
            @Param("companyId") Long companyId
    );

    void deleteByIdAndCompanyId(Long id, Long companyId);
}

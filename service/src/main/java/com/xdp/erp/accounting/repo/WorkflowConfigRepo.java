package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.WorkflowConfig;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface WorkflowConfigRepo extends BaseRepo<WorkflowConfig, Long> {
    boolean existsWorkflowConfigByCompanyIdAndEntityAndEntityTypeAndStatus(Long companyId, String entity, String entityType, Integer status);
    Optional<WorkflowConfig> findByCompanyIdAndId(Long companyId, Long id);
    Optional<WorkflowConfig> findByCompanyIdAndEntityAndEntityTypeAndStatus(Long cid, String entity, String entityType, Integer status);
    List<WorkflowConfig> findByCompanyIdAndEntityAndStatus(Long cid, String entity, Integer status);

    @Query("select w" +
            " from WorkflowConfig w " +
            " where (w.companyId = :companyId) " +
            " and w.status = 1 " +
            " order by w.name")
    List<WorkflowConfig> list(@Param("companyId") Long companyId);
}

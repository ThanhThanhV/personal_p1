package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.dto.TaskCountResponse;
import com.xdp.erp.accounting.model.GlTransHeader;
import com.xdp.erp.accounting.model.TreasuryHeader;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TreasuryHeaderRepo extends BaseRepo<TreasuryHeader, Long> {

    @Query(
            "SELECT th.id, " +
                    "th.transactionTypeId, " +
                    "th.documentNumber, " +
                    "th.fiscalYearId, " +
                    "th.periodId, " +
                    "th.exchangeRateType, " +
                    "th.exchangeRate, " +
                    "th.currencyId, " +
                    "th.BankProductTypeId, " +
                    "th.houseBankId, " +
                    "th.accountBankId, " +
                    "th.customerId, " +
                    "th.vendorId, " +
                    "th.totalAmount, " +
                    "th.transactionAmount, " +
                    "th.description, " +
                    "th.status, " +
                    "th.createDate, " +
                    "th.modifiedDate " +
                    "FROM TreasuryHeader th " +
                    "WHERE th.companyId = :cid " +
                    "AND (:search IS NULL OR :search = '' OR :search = '#' OR " +
                    "LOWER(th.documentNumber) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
                    "LOWER(th.description) LIKE LOWER(CONCAT('%', :search, '%'))) " +
                    "AND (:transactionTypeIds IS NULL OR th.transactionTypeId IN :transactionTypeIds) " +
                    "AND (:currencyIds IS NULL OR th.currencyId IN :currencyIds) " +
                    "              AND (\n" +
                    "                    :statusWork = -1\n" +
                    "                    OR (:statusWork = 0 AND th.createBy = :uid)\n" +
                    "                    OR (\n" +
                    "                        :statusWork IN (1, 2)\n" +
                    "                        AND EXISTS (\n" +
                    "                            SELECT 1\n" +
                    "                            FROM WorkflowActivity wa\n" +
                    "                            JOIN WorkflowTask wt ON wt.workflowActivityId = wa.id\n" +
                    "                            WHERE wa.companyId = :companyId\n" +
                    "                                AND wa.workflowProcessInstanceId = th.processInstanceId\n" +
                    "                                AND wt.responsibleId = :uid\n" +
                    "                                AND (\n" +
                    "                                    (:statusWork = 1 AND wt.status = 0)\n" +
                    "                                    OR (:statusWork = 2 AND wt.status IN (1, 3))\n" +
                    "                                )\n" +
                    "                        )\n" +
                    "                    )\n" +
                    "                )" +
                    "AND (:transactionStages IS NULL OR th.status IN :transactionStages)"
    )
    Page<Object[]> search(
            @Param("cid") Long cid,
            @Param("search") String search,
            @Param("transactionTypeIds") List<Long> transactionTypeIds,
            @Param("currencyIds") List<Long> currencyIds,
            @Param("transactionStages") List<Integer> transactionStages,
            @Param("statusWork") Integer statusWork,
            Pageable pageable
    );

    Optional<TreasuryHeader> findByCompanyIdAndId(Long cid, Long id);

    @Query("select p " +
            " from TreasuryHeader p" +
            " where p.companyId = :companyId" +
            " and (p.processInstanceId = :processInstanceId or (:processInstanceId = 0L and p.id = :id) ) " +
            " and (p.id  = :id or (:id = 0 and p.processInstanceId = :processInstanceId)) ")
    Optional<TreasuryHeader> findByCompanyIdAndIdOrProcessInstanceId(@Param("companyId") Long companyId,
                                                                    @Param("id") Long id,
                                                                    @Param("processInstanceId") Long processInstanceId);

    Optional<TreasuryHeader> findByCompanyIdAndProcessInstanceId(Long companyId, Long id);

    @Query("""
                SELECT
                    COUNT(prd.id) AS countAll,
                    SUM(
                        CASE WHEN EXISTS (
                            SELECT 1
                            FROM WorkflowActivity wa
                            JOIN WorkflowTask wt ON wt.workflowActivityId = wa.id
                            WHERE wa.companyId = :cid
                                AND wa.workflowProcessInstanceId = prd.processInstanceId
                                AND wt.responsibleId = :uid
                                AND wt.status = 0
                        ) THEN 1 ELSE 0 END
                    ) AS countPending,
                    SUM(
                        CASE WHEN EXISTS (
                            SELECT 1
                            FROM WorkflowActivity wa
                            JOIN WorkflowTask wt ON wt.workflowActivityId = wa.id
                            WHERE wa.companyId = :cid
                                AND wa.workflowProcessInstanceId = prd.processInstanceId
                                AND wt.responsibleId = :uid
                                AND wt.status IN (1, 3)
                        ) THEN 1 ELSE 0 END
                    ) AS countApproved,
                    SUM(
                        CASE WHEN prd.createBy = :uid THEN 1 ELSE 0 END
                    ) AS countRequest

                FROM TreasuryHeader prd
                WHERE prd.companyId = :cid and prd.status = 1
            """)
    TaskCountResponse countTaskSummary(
            @Param("cid") Long cid,
            @Param("uid") String uid
    );
}

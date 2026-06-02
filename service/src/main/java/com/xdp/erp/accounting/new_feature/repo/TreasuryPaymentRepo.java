package com.xdp.erp.accounting.new_feature.repo;

import com.xdp.erp.accounting.dto.TaskCountResponse;
import com.xdp.erp.accounting.new_feature.model.TreasuryPayment;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public interface TreasuryPaymentRepo extends BaseRepo<TreasuryPayment, Long> {

    @Query("SELECT th.id as id, " +
            "th.transactionTypeId as transactionTypeId, " +
            "th.documentNumber as documentNumber, " +
            "th.fiscalYearId as fiscalYearId, " +
            "th.periodId as periodId, " +
            "th.exchangeRateType as exchangeRateType, " +
            "th.exchangeRate as exchangeRate, " +
            "th.currencyId as currencyId, " +
            "th.houseBankId as houseBankId, " +
            "th.accountBankId as accountBankId, " +
            "th.treasuryProfileId as treasuryProfileId, " +
            "th.referenceNumber as referenceNumber, " +
            "th.customerId as customerId, " +
            "th.vendorId as vendorId, " +
            "th.totalAmount as totalAmount, " +
            "th.transactionAmount as transactionAmount, " +
            "th.description as description, " +
            "th.status as status, " +
            "th.createDate as createDate, " +
            "th.docDate as docDate, " +
            "th.treasuryType as treasuryType, " +
            "th.paymentMethod as paymentMethod, " +
            "th.modifiedDate as modifiedDate " +
            "FROM TreasuryPayment th " +
            "WHERE th.companyId = :companyId " +
            "AND (CAST(:search AS string) IS NULL OR :search = '' OR :search = '#' OR " +
            "LOWER(th.documentNumber) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
            "LOWER(th.description) LIKE LOWER(CONCAT('%', :search, '%')))" +
            "AND (0L in :transactionTypeIds OR th.transactionTypeId IN :transactionTypeIds) " +
            "AND (0L in :currencyIds OR th.currencyId IN :currencyIds) " +
            "              AND (\n" + "                    :statusWork = -1\n" + "                    " +
            "OR (:statusWork = 0 AND th.createBy = :uid)\n" + "                   " +
            " OR (\n" + "                        :statusWork IN (1, 2)\n" +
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
            "                )")
    Page<Map<String, Object>> search(@Param("companyId") Long companyId, @Param("uid") String uid, @Param("search") String search, @Param("transactionTypeIds") List<Long> transactionTypeIds, @Param("currencyIds") List<Long> currencyIds, @Param("statusWork") Integer statusWork, Pageable pageable);

    @Query("SELECT th.id as id, " +
            "th.transactionTypeId as transactionTypeId, " +
            "th.documentNumber as documentNumber, " +
            "th.fiscalYearId as fiscalYearId, " +
            "th.periodId as periodId, " +
            "th.exchangeRateType as exchangeRateType, " +
            "th.exchangeRate as exchangeRate, " +
            "th.currencyId as currencyId, " +
            "th.houseBankId as houseBankId, " +
            "th.accountBankId as accountBankId, " +
            "th.treasuryProfileId as treasuryProfileId, " +
            "th.referenceNumber as referenceNumber, "  +
            "th.customerId as customerId, " +
            "th.vendorId as vendorId, " +
            "th.totalAmount as totalAmount, " +
            "th.transactionAmount as transactionAmount, " +
            "th.description as description, " +
            "th.status as status, " +
            "th.createDate as createDate, " +
            "th.docDate as docDate, " +
            "th.treasuryType as treasuryType, " +
            "th.paymentMethod as paymentMethod, " +
            "th.modifiedDate as modifiedDate " +
            "FROM TreasuryPayment th " +
            "WHERE th.companyId = :companyId " +
            "AND (CAST(:search AS string) IS NULL OR :search = '' OR :search = '#' OR " +
            "LOWER(th.documentNumber) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
            "LOWER(th.description) LIKE LOWER(CONCAT('%', :search, '%')))" +
            "AND (0L in :transactionTypeIds OR th.transactionTypeId IN :transactionTypeIds) " +
            "AND (0L in :currencyIds OR th.currencyId IN :currencyIds) ")
    Page<Map<String, Object>> searchAll(@Param("companyId") Long companyId, @Param("uid") String uid, @Param("search") String search, @Param("transactionTypeIds") List<Long> transactionTypeIds, @Param("currencyIds") List<Long> currencyIds, Pageable pageable);


    Optional<TreasuryPayment> findByCompanyIdAndId(Long cid, Long id);
    Optional<TreasuryPayment> findByCompanyIdAndReferenceTransactionId(Long companyId, Long referenceTransactionId);

    @Query("select p " +
            " from TreasuryPayment p" +
            " where p.companyId = :companyId" +
            " and (p.processInstanceId = :processInstanceId or (:processInstanceId = 0L and p.id = :id) ) " +
            " and (p.id  = :id or (:id = 0 and p.processInstanceId = :processInstanceId)) ")
    Optional<TreasuryPayment> findByCompanyIdAndIdOrProcessInstanceId(@Param("companyId") Long companyId, @Param("id") Long id, @Param("processInstanceId") Long processInstanceId);

    Optional<TreasuryPayment> findByCompanyIdAndProcessInstanceId(Long companyId, Long id);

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

                FROM TreasuryPayment prd
                WHERE prd.companyId = :cid and prd.status = 1
            """)
    TaskCountResponse countTaskSummary(@Param("cid") Long cid, @Param("uid") String uid);
}

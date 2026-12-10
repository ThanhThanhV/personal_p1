package com.xdp.erp.accounting.new_feature.repo;

import com.xdp.erp.accounting.dto.TaskCountResponse;
import com.xdp.erp.accounting.new_feature.dto.TreasuryTransactionReportDTO;
import com.xdp.erp.accounting.new_feature.dto.filter.TreasuryTransactionFilter;
import com.xdp.erp.accounting.new_feature.model.TreasuryHeader;
import com.xdp.erp.accounting.new_feature.model.TreasuryTransaction;
import com.xdp.lib.repo.BaseRepo;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

@Repository
public interface TreasuryTransactionRepo extends BaseRepo<TreasuryTransaction, Long> {

    Optional<TreasuryTransaction> findByTreasuryProfileIdAndCompanyIdAndType(Long profileId, Long companyId, String type);

    // Tra giao dịch gốc theo id (cancelFromId FE truyền lên) khi tạo giao dịch hủy - xem
    // TreasuryTransactionService#resolveRootTransactionForCancel.
    Optional<TreasuryTransaction> findByCompanyIdAndId(Long companyId, Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from TreasuryTransaction t where t.companyId = :companyId and t.id = :id")
    Optional<TreasuryTransaction> findByCompanyIdAndIdForUpdate(
            @Param("companyId") Long companyId,
            @Param("id") Long id
    );

    List<TreasuryTransaction> findByForecastIdAndCancelStatus(Long forecastId, Integer cancelStatus);

    Optional<TreasuryTransaction> findByCompanyIdAndForecastId(Long companyId, Long forecastId);

    @Query("""
        SELECT t
        FROM TreasuryTransaction t
        WHERE t.companyId = :companyId
          AND t.treasuryTransactionState = :transactionState
          AND t.treasuryProfileId IN :treasuryProfileIds
          AND t.state IN :states
          AND t.type IN :types
          AND t.cancelStatus IN :cancelStatuses
        ORDER BY t.periodFrom ASC
        """)
    List<TreasuryTransaction> findTransactionsForProcessing(
            @Param("companyId") Long companyId,
            @Param("transactionState") Integer transactionState,
            @Param("treasuryProfileIds") List<Long> treasuryProfileIds,
            @Param("states") List<String> states,
            @Param("types") List<String> types,
            @Param("cancelStatuses") List<Integer> cancelStatuses);

    Optional<List<TreasuryTransaction>> findByIdInAndCompanyId(List<Long> ids, Long companyId);

    TreasuryTransaction findByIdAndStatus(Long id, Integer status);

    void deleteByForecastIdIn(List<Long> treasuryForecastIds);

    @Query("""
        SELECT
                t.id as id,
                t.code as code,
                t.treasuryProfileId as profileId,
                p.code as profileCode,
                p.name as profileName,
                p.treasuryType as treasuryType,
                p.contractCode as contractCode,
                p.effectiveDate as effectiveDate,
                p.lenderId as lenderId,
                p.borrowerId as borrowerId,
                p.lenderBank as lenderBank,
                p.borrowerBank as borrowerBank,
                p.lenderBankAccount as lenderBankAccount,
                p.borrowerBankAccount as borrowerBankAccount,
                t.forecastId as forecastId,
                p.description as description,
                t.productTypeId as productTypeId,
                t.cashflowTypeId as cashflowTypeId,
                t.currencyId as currencyId,
                t.exchangeRate as exchangeRate,
                t.customerId as customerId,
                t.bankAccount as bankAccount,
                t.bank as bank,
                t.periodFrom as periodFrom,
                t.periodTo as periodTo,
                t.paymentMethod as paymentMethod,
                t.profileAmount as profileAmount,
                t.totalDue as totalDue,
                t.documentNumber as documentNumber,
                t.transactionTypeId as transactionTypeId,
                t.docDate as docDate,
                t.postingDate as postingDate,
                t.paidAmount as paidAmount,
                t.type as type,
                t.state as state,
                t.treasuryTransactionState as treasuryTransactionState,
                t.postingType as postingType,
                t.rootDocumentNumber as rootDocumentNumber,
                t.cancelStatus as cancelStatus
        FROM TreasuryTransaction t
        JOIN TreasuryProfile p ON t.treasuryProfileId = p.id
        WHERE t.status = 1
        AND t.companyId = :cid
        
        AND (p.profileType IS NULL OR p.profileType IN ('LOAN', 'DEPOSIT'))

        AND (
            coalesce(:#{#filter.keyword}, '#') = '#'
            OR lower(t.description) like lower(concat('%', :#{#filter.keyword}, '%'))
            OR lower(t.code) like lower(concat('%', :#{#filter.keyword}, '%'))
            OR lower(t.documentNumber) like lower(concat('%', :#{#filter.keyword}, '%'))
            OR lower(p.code) like lower(concat('%', :#{#filter.keyword}, '%'))
            OR lower(p.name) like lower(concat('%', :#{#filter.keyword}, '%'))
            OR lower(p.contractCode) like lower(concat('%', :#{#filter.keyword}, '%'))
        )
        
        AND (
            :#{#filter.periodFrom == NULL} = true
            OR t.periodFrom >= :#{#filter.periodFrom}
        )

        AND (
            :#{#filter.periodTo == NULL} = true
            OR t.periodTo <= :#{#filter.periodTo}
        )
        
        and (
            :#{#filter.objectId == null} = true
            or p.lenderId = :#{#filter.objectId}
            or p.borrowerId = :#{#filter.objectId}
        )
        
        AND t.treasuryTransactionState IN :#{#filter.treasuryTransactionStates}

        AND t.type IN :#{#filter.types}

        AND t.state IN :#{#filter.states}
        
        order by t.createDate desc
        
        """)
    Page<Map<String, Object>> search(@Param("filter") TreasuryTransactionFilter filter,
                                     @Param("cid") Long cid,
                                     @Param("uid") String uid,
                                     Pageable pageable);

    @Modifying
    @Query("""
    UPDATE TreasuryTransaction t
    SET t.state = 'OVERDUE'
    WHERE t.state = 'PENDING'
      AND t.periodTo < CURRENT_TIMESTAMP
    """)
    int updateOverdueTransactions();

    @Query("""
    SELECT t
    FROM TreasuryTransaction t
    WHERE t.state IN ('PENDING', 'OVERDUE')
      AND t.periodTo < :today
    """)
    List<TreasuryTransaction> findOverdueTransactions(@Param("today") Instant today);

    @Query("""
                SELECT
                    COUNT(prd.id) AS countAll,
                    SUM(
                        CASE WHEN EXISTS (
                            SELECT 1
                            FROM WorkflowTask wt
                            INNER JOIN WorkflowTaskInvolve  wi ON wt.id = wi.taskId
                            WHERE wt.rootId = prd.id
                                        AND wi.involveType = 'user'
                                        AND wi.role = 'responsible'
                                        AND wi.involveId = :uid
                                        AND wt.status = 0
                        ) OR EXISTS (
                            SELECT 1
                            FROM WorkflowTask wt
                            INNER JOIN WorkflowTaskInvolve wi ON wt.id = wi.taskId
                            INNER JOIN WorkflowGroup wg ON wi.involveId = wg.code AND wg.companyId = :cid
                            WHERE wt.rootId = prd.id
                                        AND wi.involveType = 'group'
                                        AND wi.role = 'responsible'
                                        AND function('array_position', wg.involveIds, :uid) IS NOT NULL
                                        AND wt.status = 0
                        ) THEN 1 ELSE 0 END
                    ) AS countPending,
                    SUM(
                            CASE
                                WHEN EXISTS (
                                    SELECT 1
                                    FROM WorkflowTask wt
                                    INNER JOIN WorkflowTaskInvolve wi ON wt.id = wi.taskId
                                    WHERE wt.rootId = prd.id
                                        AND wi.involveType = 'user'
                                        AND wi.role = 'responsible'
                                        AND wi.involveId = :uid
                                        AND wt.status IN (1, 3)
                                ) OR EXISTS (
                                    SELECT 1
                                    FROM WorkflowTask wt
                                    INNER JOIN WorkflowTaskInvolve wi ON wt.id = wi.taskId
                                    INNER JOIN WorkflowGroup wg ON wi.involveId = wg.code AND wg.companyId = :cid
                                    WHERE wt.rootId = prd.id
                                        AND wi.involveType = 'group'
                                        AND wi.role = 'responsible'
                                        AND function('array_position', wg.involveIds, :uid) IS NOT NULL
                                        AND wt.status IN (1, 3)
                                )
                                THEN 1 ELSE 0
                            END
                        ) AS countApproved,
                    SUM(
                        CASE WHEN prd.createBy = :uid THEN 1 ELSE 0 END
                    ) AS countRequest

                FROM TreasuryTransaction prd
                WHERE prd.companyId = :cid and prd.status = 1
            """)
    TaskCountResponse countTaskSummary(
            @Param("cid") Long cid,
            @Param("uid") String uid
    );

    List<TreasuryTransaction> findByForecastIdInAndTreasuryTransactionStateIn(Collection<Long> forecastIds, Collection<Integer> states);

    @Query("""
    SELECT DISTINCT t
    FROM TreasuryTransaction t
    JOIN TransactionPaymentHistory h
        ON t.id = h.treasuryTransactionId
    WHERE h.treasuryHeaderId IN :treasuryPaymentIds
    """)
    List<TreasuryTransaction> findByPaymentIdIn(
            @Param("treasuryPaymentIds") List<Long> treasuryPaymentIds
    );

    List<TreasuryTransaction> findByCompanyIdAndForecastIdIn(Long companyId, List<Long> forecastIds);


    // Dòng phẳng báo cáo giao dịch vay/tiền gửi (chỉ giao dịch đã duyệt - treasuryTransactionState = 3),
    // lọc theo postingDate (Ngày hạch toán), hồ sơ vay/loại vay/trạng thái (0/'#' trong list = wildcard/
    // "tất cả") và search tự do theo mã chứng từ/diễn giải/ngân hàng. Xem TreasuryTransactionService#transactionReport.
    @Query("""
        select new com.xdp.erp.accounting.new_feature.dto.TreasuryTransactionReportDTO(
            t.id, t.documentNumber, t.docDate, t.postingDate,
            t.treasuryProfileId, p.code, p.name,
            t.type, t.bank, t.bankAccount,
            t.totalDue,
            t.description, t.state
        )
        from TreasuryTransaction t
        join TreasuryProfile p on p.id = t.treasuryProfileId
        where t.companyId = :cid
        and t.status = 1
        and t.treasuryTransactionState = 3
        and (t.treasuryProfileId in :treasuryProfileIds or 0 in :treasuryProfileIds)
        and (t.type in :types or '#' in :types)
        and (t.state in :states or '#' in :states)
        and (
            coalesce(:search, '#') = '#'
            or lower(t.documentNumber) like lower(concat('%', :search, '%'))
            or lower(t.description) like lower(concat('%', :search, '%'))
            or lower(t.bank) like lower(concat('%', :search, '%'))
        )
        and t.postingDate >= :fromDate
        and t.postingDate <= :toDate
        order by p.code asc, t.postingDate asc, t.documentNumber asc
        """)
    List<TreasuryTransactionReportDTO> listTransactionReport(
            @Param("cid") Long cid,
            @Param("treasuryProfileIds") List<Long> treasuryProfileIds,
            @Param("types") List<String> types,
            @Param("states") List<String> states,
            @Param("search") String search,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate
    );

    @Query(value = "select company_name, address from md_service.erp_company_code where company_id = :cid limit 1", nativeQuery = true)
    List<Object[]> getCompanyInfo(@Param("cid") Long cid);

    @Query("""
    SELECT t
    FROM TreasuryTransaction t
    JOIN TransactionPaymentHistory h ON t.id = h.treasuryTransactionId
    WHERE h.treasuryTransactionId = :treasuryTransactionId
    AND h.state = :state
    AND h.companyId = :cid
    """)
    List<TreasuryTransaction> getExistingPaymentByTransactionId(
            @Param("cid") Long cid,
            @Param("treasuryTransactionId") Long treasuryTransactionId,
            @Param("state") String state
    );

    @Query("select h from TreasuryTransaction h " +
            "where h.companyId = :cid and h.treasuryTransactionState != :transactionStage and h.status = :status and h.cancelFromId = :cancelFromId")
    TreasuryTransaction getByCancelFromIdAndTransactionStage(
            @Param("cid") Long cid,
            @Param("status") Integer status,
            @Param("cancelFromId") Long cancelFromId,
            @Param("transactionStage") Integer transactionStage
    );

    @Query("""
        SELECT COALESCE(SUM(t.paidAmount), 0)
        FROM TreasuryTransaction t
        WHERE t.forecastId = :forecastId
          AND t.type = :type
    """)
    BigDecimal sumPaidAmountByForecastIdAndType(@Param("forecastId") Long forecastId, @Param("type") String type);

    List<TreasuryTransaction> findByCompanyIdAndCodeIn(Long companyId, Set<String> codes);
}

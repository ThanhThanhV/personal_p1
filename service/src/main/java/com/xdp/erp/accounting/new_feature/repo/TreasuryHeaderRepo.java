package com.xdp.erp.accounting.new_feature.repo;

import com.xdp.erp.accounting.dto.TaskCountResponse;
import com.xdp.erp.accounting.new_feature.dto.filter.TreasuryHeaderFilter;
import com.xdp.erp.accounting.new_feature.model.TreasuryHeader;
import com.xdp.lib.repo.BaseRepo;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public interface TreasuryHeaderRepo extends BaseRepo<TreasuryHeader, Long> {

    @Query(
            "SELECT th.id as id, " +
                    "th.transactionTypeId as transactionTypeId, " +
                    "th.documentNumber as documentNumber, " +
                    "th.fiscalYearId as fiscalYearId, " +
                    "th.periodId as periodId, " +
                    "th.exchangeRate as exchangeRate, " +
                    "th.currencyId as currencyId, " +
                    "th.bankProductTypeId as bankProductTypeId, " +
                    "th.houseBankId as houseBankId, " +
                    "th.accountBankId as accountBankId, " +
                    "th.customerId as customerId, " +
                    "th.vendorId as vendorId, " +
                    "th.totalAmount as totalAmount, " +
                    "th.transactionAmount as transactionAmount, " +
                    "th.description as description, " +
                    "th.status as status, " +
                    "th.createDate as createDate, " +
                    "th.modifiedDate as modifiedDate " +
                    "FROM TreasuryHeader th " +
                    "WHERE th.companyId = :companyId " +
                    "AND (CAST(:search AS string) IS NULL OR :search = '' OR :search = '#' OR " +
                    "LOWER(th.documentNumber) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
                    "LOWER(th.description) LIKE LOWER(CONCAT('%', :search, '%')))" +
                    "AND (0L in :transactionTypeIds OR th.transactionTypeId IN :transactionTypeIds) " +
                    "AND (0L in :currencyIds OR th.currencyId IN :currencyIds) " +
                    "              AND (:statusWork = -1" +
                    "                    OR (:statusWork = 0 AND th.createBy = :uid)" +
                    "                    OR (:statusWork IN (1, 2)" +
                    "                        AND (EXISTS (SELECT 1 FROM WorkflowTask wt" +
                    "                            JOIN WorkflowTaskInvolve wi ON wt.id = wi.taskId" +
                    "                            WHERE  wt.rootId = th.id " +
                    "                            AND wi.involveType = 'user'" +
                    "                            AND wi.role = 'responsible'" +
                    "                                AND wi.involveId = :uid" +
                    "                                AND ((:statusWork = 1 AND wt.status = 0) " +
                    "                                    OR (:statusWork = 2 AND wt.status IN (1, 3)))))" +
                    "                              OR exists (select 1 from WorkflowTask wt" +
                    "                            inner join WorkflowTaskInvolve wi on wt.id = wi.taskId" +
                    "                            inner join WorkflowGroup wg on wi.involveId = wg.code and wg.companyId = :companyId" +
                    "                                       where wt.rootId = th.id" +
                    "                                         and wi.involveType = 'group'" +
                    "                                         and wi.role = 'responsible'" +
                    "                                         and function('array_position', wg.involveIds, :uid) is not null" +
                    "                                         and ((:statusWork = 1 AND wt.status = 0) " +
                    "                                             OR (:statusWork = 2 AND wt.status IN (1, 3))))   )) "
    )
    Page<Map<String, Object>> search(
            @Param("companyId") Long companyId,
            @Param("uid") String uid,
            @Param("search") String search,
            @Param("transactionTypeIds") List<Long> transactionTypeIds,
            @Param("currencyIds") List<Long> currencyIds,
            @Param("statusWork") Integer statusWork,
            Pageable pageable
    );

    @Query("""
    select
        th.id as id,
        th.documentNumber as documentNumber,
        th.docDate as docDate,
        th.postingDate as postingDate,
        th.periodId as periodId,
        th.customerId as customerId,
        th.vendorId as vendorId,
        th.description as description,
        th.treasuryType as treasuryType,
        th.transactionTypeId as transactionTypeId,
        th.currencyId as currencyId,
        th.paymentMethod as paymentMethod,
        th.totalAmount as totalAmount,
        th.fiscalYearId as fiscalYearId,
        th.exchangeRate as exchangeRate,
        th.bankProductTypeId as bankProductTypeId,
        th.houseBankId as houseBankId,
        th.accountBankId as accountBankId,
        th.transactionAmount as transactionAmount,
        th.transactionStage as transactionStage,
        th.type as type,
        th.state as state,
        th.bill as bill,
        th.billType as billType,
        th.apDocType as apDocType,
        th.appRoot as appRoot,
        th.treasuryProfileId as treasuryProfileId,
        th.productTypeId as productTypeId,
        th.createDate as createDate,
        th.modifiedDate as modifiedDate,
        tp.code as treasuryProfileCode,
        tp.name as treasuryProfileName,
        th.transDocType as transDocType,
        th.postingType as postingType,
        th.rootDocumentNumber as rootDocumentNumber,
        th.cancelStatus as cancelStatus
    from TreasuryHeader th
    join TreasuryProfile tp on tp.id = th.treasuryProfileId
    where th.status = 1
    and th.companyId = :#{#cid}

    and (
        :#{#filter.startDate == null} = true
        or th.docDate >= :#{#filter.startDate}
    )

    and (
        :#{#filter.endDate == null} = true
        or th.docDate <= :#{#filter.endDate}
    )
    
    and (
        :#{#filter.transDocTypes == null} = true
        or th.transDocType IN :#{#filter.transDocTypes}
    )

    and (
        coalesce(:#{#filter.keyword}, '#') = '#'
        or lower(th.documentNumber) like lower(concat('%', :#{#filter.keyword}, '%'))
        or lower(th.description) like lower(concat('%', :#{#filter.keyword}, '%'))
        or lower(th.bill) like lower(concat('%', :#{#filter.keyword}, '%'))
        or lower(tp.code) like lower(concat('%', :#{#filter.keyword}, '%'))
        or lower(tp.name) like lower(concat('%', :#{#filter.keyword}, '%'))
    )
    
    AND th.transactionStage IN :#{#filter.transactionStages}

    order by th.createDate desc
    """)
    Page<Map<String, Object>> searchList(@Param("filter") TreasuryHeaderFilter filter,
                                         @Param("cid") Long cid,
                                         @Param("uid") String uid,
                                         Pageable pageable);

    Optional<TreasuryHeader> findByCompanyIdAndId(Long cid, Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from TreasuryHeader h where h.companyId = :cid and h.id in :ids order by h.id")
    List<TreasuryHeader> findByCompanyIdAndIdInForUpdate(
            @Param("cid") Long cid,
            @Param("ids") Collection<Long> ids
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from TreasuryHeader h where h.companyId = :cid and h.id = :id")
    Optional<TreasuryHeader> findByCompanyIdAndIdForUpdate(
            @Param("cid") Long cid,
            @Param("id") Long id
    );

    @Query("""
        select h.id
        from TreasuryHeader h
        where h.companyId = :companyId
          and h.status = :status
          and h.id in :headerIds
          and (h.cancelStatus is null or h.cancelStatus = :normalCancelStatus)
          and not exists (
              select c.id
              from TreasuryHeader c
              where c.companyId = :companyId
                and c.status = :status
                and c.cancelFromId = h.id
                and (c.transactionStage is null or c.transactionStage <> :rejectedStage)
          )
        """)
    List<Long> findEligibleHeadersForCancellation(
            @Param("companyId") Long companyId,
            @Param("status") Integer status,
            @Param("normalCancelStatus") Integer normalCancelStatus,
            @Param("rejectedStage") Integer rejectedStage,
            @Param("headerIds") List<Long> headerIds
    );

    List<TreasuryHeader> findByCompanyIdAndIdIn(Long cid, List<Long> ids);

    @Query("select h from TreasuryHeader h " +
            "where h.companyId = :cid and h.transactionStage != :transactionStage and h.status = :status and h.cancelFromId = :cancelFromId")
    TreasuryHeader getByCancelFromIdAndTransactionStage(
            @Param("cid") Long cid,
            @Param("status") Integer status,
            @Param("cancelFromId") Long cancelFromId,
            @Param("transactionStage") Integer transactionStage
    );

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

                FROM TreasuryHeader prd
                WHERE prd.companyId = :cid and prd.status = 1
            """)
    TaskCountResponse countTaskSummary(
            @Param("cid") Long cid,
            @Param("uid") String uid
    );

    Optional<TreasuryHeader> findByBillAndCompanyId(String invoiceNumber, Long companyId);

    // Dòng phẳng TreasuryHeader x TreasuryDetails (chỉ chứng từ đã duyệt) dùng làm nguồn "đúng" để
    // rebuild/reconcile AccountTreasuryHistory. Mirror ApTransHeaderRepo#listByApUpdateHistory.
    @Query(value = "select new com.xdp.erp.accounting.new_feature.dto.TreasuryUpdateAccountHistoryDTO(" +
            "th.id" +
            ", th.companyId" +
            ", th.createBy" +
            ", th.treasuryProfileId" +
            ", th.postingDate" +
            ", th.periodId" +
            ", td.id" +
            ", td.recordType" +
            ", td.accountId" +
            ", td.localAmount) " +
            " from TreasuryHeader th " +
            " inner join TreasuryDetails td on td.treasuryHeaderId = th.id and td.status = 1 " +
            " where th.companyId = :companyId " +
            " and (th.treasuryProfileId in :treasuryProfileIds or 0 in :treasuryProfileIds) " +
            " and (th.periodId in :periodIds or 0 in :periodIds) " +
            " and (td.accountId in :accountIds or 0 in :accountIds) " +
            " and th.status = 1" +
            " and th.transactionStage = 3" +
            " and not (th.transDocType = 3 and th.disbursementVendorId is not null and td.vendorId = th.disbursementVendorId " +
            " and exists (select 1 from TreasuryDetails td2 where td2.treasuryHeaderId = th.id and td2.status = 1 " +
            " and (td2.accountId in :accountIds or 0 in :accountIds) and (td2.vendorId is null or td2.vendorId <> th.disbursementVendorId)))"
    )
    List<com.xdp.erp.accounting.new_feature.dto.TreasuryUpdateAccountHistoryDTO> listByTreasuryUpdateHistory(
            @Param("companyId") Long companyId,
            @Param("treasuryProfileIds") List<Long> treasuryProfileIds,
            @Param("periodIds") List<Long> periodIds,
            @Param("accountIds") List<Long> accountIds
    );

    // Dòng phẳng chứng từ x dòng chi tiết TK tiền (chỉ chứng từ đã duyệt, chỉ TK loại tiền) dùng cho báo
    // cáo chi tiết thanh toán vay/tiền gửi. Xem TreasuryHeaderService#paymentDetailReport.
    @Query("""
        select new com.xdp.erp.accounting.new_feature.dto.TreasuryPaymentDetailRawDTO(
            th.id, th.treasuryProfileId, tp.code, tp.name, tp.treasuryType, tp.borrowerId, tp.lenderId,
            th.documentNumber, th.postingDate, th.periodId, td.accountId, td.recordType, td.localAmount, td.description,
            tp.contractId, th.vendorId, th.disbursementVendorId, th.customerId, td.vendorId
        )
        from TreasuryHeader th
        join TreasuryProfile tp on tp.id = th.treasuryProfileId
        join TreasuryDetails td on td.treasuryHeaderId = th.id and td.status = 1
        where th.companyId = :companyId
        and th.status = 1
        and th.transactionStage = 3
        and (th.treasuryProfileId in :treasuryProfileIds or 0 in :treasuryProfileIds)
        and td.accountId in :cashAccountIds
        and th.postingDate >= :fromDate
        and th.postingDate <= :toDate
        and not (
            th.transDocType = 3
            and th.disbursementVendorId is not null
            and td.vendorId = th.disbursementVendorId
            and exists (
                select 1 from TreasuryDetails td2
                where td2.treasuryHeaderId = th.id
                and td2.status = 1
                and td2.accountId in :cashAccountIds
                and (td2.vendorId is null or td2.vendorId <> th.disbursementVendorId)
            )
        )
        order by tp.code asc, th.postingDate asc, th.documentNumber asc
        """)
    List<com.xdp.erp.accounting.new_feature.dto.TreasuryPaymentDetailRawDTO> listPaymentDetailLines(
            @Param("companyId") Long companyId,
            @Param("treasuryProfileIds") List<Long> treasuryProfileIds,
            @Param("cashAccountIds") List<Long> cashAccountIds,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate
    );

    // Tài khoản đối ứng (không thuộc TK tiền) của các chứng từ trên, dùng ghép cột "Tài khoản đối ứng".
    @Query("""
        select new com.xdp.erp.accounting.new_feature.dto.TreasuryCounterAccountRawDTO(td.treasuryHeaderId, td.accountId)
        from TreasuryDetails td
        where td.status = 1
        and td.treasuryHeaderId in :treasuryHeaderIds
        and td.accountId not in :cashAccountIds
        """)
    List<com.xdp.erp.accounting.new_feature.dto.TreasuryCounterAccountRawDTO> listCounterAccounts(
            @Param("treasuryHeaderIds") List<Long> treasuryHeaderIds,
            @Param("cashAccountIds") List<Long> cashAccountIds
    );

    List<TreasuryHeader> findByCompanyIdAndCashflowTypeIdAndStatus(Long companyId, Long cashflowTypeId, Integer status);

    @Query("""
        select th.treasuryProfileId, coalesce(th.disbursementVendorId, th.vendorId), th.customerId
        from TreasuryHeader th
        where th.companyId = :companyId
        and th.status = 1
        and th.transactionStage = 3
        and th.treasuryProfileId in :profileIds
        and (th.disbursementVendorId is not null or th.vendorId is not null or th.customerId is not null)
        order by th.postingDate desc, th.id desc
        """)
    List<Object[]> findFallbackPartnerByProfileIds(
            @Param("companyId") Long companyId,
            @Param("profileIds") Collection<Long> profileIds
    );
}

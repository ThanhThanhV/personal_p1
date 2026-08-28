package com.xdp.erp.accounting.new_feature.repo;

import com.xdp.erp.accounting.dto.TaskCountResponse;
import com.xdp.erp.accounting.new_feature.dto.filter.TreasuryProfileFilter;
import com.xdp.erp.accounting.new_feature.dto.filter.TreasuryProfileHistoryFilter;
import com.xdp.erp.accounting.new_feature.model.TreasuryProfile;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.data.domain.Pageable;

import java.util.Map;
import java.util.Optional;

@Repository
public interface TreasuryProfileRepo extends BaseRepo<TreasuryProfile, Long> {

    @Query("""
        select
                    lp.id as id,
                    lp.code as code,
                    lp.name as name,
                    lp.contractCode as contractCode,
                    lp.productTypeId as productTypeId,
                    lp.cashFlowTypeId as cashFlowTypeId,
                    lp.treasuryType as treasuryType,
                    lp.effectiveDate as effectiveDate,
                    lp.disbursementDate as disbursementDate,
                    lp.maturityDate as maturityDate,
                    lp.term as term,
                    lp.termUnit as termUnit,
                    lp.description as description,
                    lp.paymentMethod as paymentMethod,
                    lp.disbursementMethod as disbursementMethod,
                    lp.currencyId as currencyId,
                    lp.exchangeRateType as exchangeRateType,
                    lp.exchangeRateTypeId as exchangeRateTypeId,
                    lp.exchangeRateId as exchangeRateId,
                    lp.exchangeRate as exchangeRate,
                    lp.amount as amount,
                    lp.treasuryProfileState as state,
                    lp.lenderId as lenderId,
                    lp.lenderBankAccount as lenderBankAccount,
                    lp.lenderBank as lenderBank,
                    lp.borrowerId as borrowerId,
                    lp.borrowerBankAccount as borrowerBankAccount,
                    lp.borrowerBank as borrowerBank,
                    lp.loanAmountLcy as loanAmountLcy,
                    lp.loanAmountFcy as loanAmountFcy,
                    lp.totalPrincipalPaidLcy as totalPrincipalPaidLcy,
                    lp.totalPrincipalPaidFcy as totalPrincipalPaidFcy,
                    lp.remainingPrincipalLcy as remainingPrincipalLcy,
                    lp.remainingPrincipalFcy as remainingPrincipalFcy,
                    lp.totalInterestLcy as totalInterestLcy,
                    lp.totalInterestFcy as totalInterestFcy,
                    lp.totalInterestPaidLcy as totalInterestPaidLcy,
                    lp.totalInterestPaidFcy as totalInterestPaidFcy,
                    lp.createDate as createDate,
                    lp.modifiedDate as modifiedDate
        from TreasuryProfile lp
        where lp.status = 1

        and (
            :#{#filter.startDate == null} = true
            or lp.disbursementDate >= :#{#filter.startDate}
        )

        and (
            :#{#filter.endDate == null} = true
            or lp.disbursementDate <= :#{#filter.endDate}
        )

        and (
            :#{#filter.keyword} = '#'
            or lower(lp.code) like lower(concat('%', :#{#filter.keyword}, '%'))
            or lower(lp.contractCode) like lower(concat('%', :#{#filter.keyword}, '%'))
            or lower(lp.description) like lower(concat('%', :#{#filter.keyword}, '%'))
            or lower(lp.name) like lower(concat('%', :#{#filter.keyword}, '%'))
            or lower(lp.documentNumber) like lower(concat('%', :#{#filter.keyword}, '%'))
        )
        
        order by lp.createDate desc

        """)
    Page<Map<String, Object>> search(@Param("filter") TreasuryProfileFilter filter, Pageable pageable);

    @Query("""
        select
                    ph.id as id,
                    ph.createBy as createBy,
                    ph.createDate as createDate,
                    ph.version as version
        from TreasuryProfileHistory ph
        where ph.status = 1
        and ph.treasuryProfileId = :#{#filter.treasuryProfileId}

        and (
            :#{#filter.startDate == null} = true
            or ph.createDate >= :#{#filter.startDate}
        )

        and (
            :#{#filter.endDate == null} = true
            or ph.createDate <= :#{#filter.endDate}
        )
        order by ph.createDate desc
        """)
    Page<Map<String, Object>> searchHistory(@Param("filter") TreasuryProfileHistoryFilter filter, Long cid, String uid, Pageable pageable);

    Optional<TreasuryProfile> findByCompanyIdAndId(Long companyId, Long id);

    Optional<TreasuryProfile> findByIdAndStatus(Long id, Integer status);

//    Optional<TreasuryProfile> findByCompanyIdAndProcessInstanceId(Long companyId, Long id);

//    @Query("select p " +
//            " from TreasuryProfile p" +
//            " where p.companyId = :companyId" +
//            " and (p.processInstanceId = :processInstanceId or (:processInstanceId = 0L and p.id = :id) ) " +
//            " and (p.id  = :id or (:id = 0 and p.processInstanceId = :processInstanceId)) ")
//    Optional<TreasuryProfile> findByCompanyIdAndIdOrProcessInstanceId(@Param("companyId") Long companyId,
//                                                                      @Param("id") Long id,
//                                                                      @Param("processInstanceId") Long processInstanceId);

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

                FROM TreasuryProfile prd
                WHERE prd.companyId = :cid and prd.status = 1
            """)
    TaskCountResponse countTaskSummary(
            @Param("cid") Long cid,
            @Param("uid") String uid
    );
}

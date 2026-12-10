package com.xdp.erp.accounting.new_feature.repo;

import com.xdp.erp.accounting.dto.TaskCountResponse;
import com.xdp.erp.accounting.new_feature.dto.TreasuryProfileReportDTO;
import com.xdp.erp.accounting.new_feature.dto.filter.TreasuryProfileFilter;
import com.xdp.erp.accounting.new_feature.dto.request.TreasuryProfileReportRequest;
import com.xdp.erp.accounting.new_feature.model.TreasuryProfile;
import com.xdp.lib.repo.BaseRepo;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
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
                        lp.cashflowTypeId as cashflowTypeId,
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
                        lp.exchangeRateTypeId as exchangeRateTypeId,
                        lp.exchangeRateType as exchangeRateType,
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
                        lp.totalDisbursedAmountLcy as totalDisbursedAmountLcy,
                        lp.totalDisbursedAmountFcy as totalDisbursedAmountFcy,
                        lp.limitAmount as limitAmount,
                        lp.balance as balance,
                        lp.createDate as createDate,
                        lp.modifiedDate as modifiedDate,
                        lp.profileType as profileType,
                        lp.customerId as customerId,
                        lp.vendorId as vendorId,
                        lp.investmentType as investmentType,
                        lp.committedOwnershipPercentage as committedOwnershipPercentage,
                        lp.capitalContributionDeadline as capitalContributionDeadline
            from TreasuryProfile lp
            where lp.status = 1
            and lp.companyId = :#{#filter.cid}

            and (
                :#{#filter.startDate == null} = true
                or lp.disbursementDate >= :#{#filter.startDate}
            )

            and (
                :#{#filter.endDate == null} = true
                or lp.disbursementDate <= :#{#filter.endDate}
            )

            and (
                :#{#filter.term == null} = true
                or lp.term = :#{#filter.term}
            )

            and (
                :#{#filter.termUnit == null} = true
                or lp.termUnit = :#{#filter.termUnit}
            )

            and (
                :#{#filter.objectId == null} = true
                or lp.lenderId = :#{#filter.objectId}
                or lp.borrowerId = :#{#filter.objectId}
            )

            and (
                :#{#filter.treasuryProfileStates == null} = true
                or lp.treasuryProfileState IN :#{#filter.treasuryProfileStates}
            )

            and (
                :#{#filter.keyword} = '#'
                or lower(lp.code) like lower(concat('%', :#{#filter.keyword}, '%'))
                or lower(lp.contractCode) like lower(concat('%', :#{#filter.keyword}, '%'))
                or lower(lp.description) like lower(concat('%', :#{#filter.keyword}, '%'))
                or lower(lp.name) like lower(concat('%', :#{#filter.keyword}, '%'))
                or lower(lp.documentNumber) like lower(concat('%', :#{#filter.keyword}, '%'))
            )
            
            and (
                :#{#filter.profileTypes == null} = true
                or lp.profileType IN :#{#filter.profileTypes}
            )

            and (
                :#{#filter.customerIds == null} = true
                or lp.customerId IN :#{#filter.customerIds}
            )

            and (
                :#{#filter.vendorIds == null} = true
                or lp.vendorId IN :#{#filter.vendorIds}
            )

            order by lp.createDate desc

            """)
    Page<Map<String, Object>> search(@Param("filter") TreasuryProfileFilter filter, Pageable pageable);

    Optional<TreasuryProfile> findByCompanyIdAndId(Long companyId, Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from TreasuryProfile p where p.companyId = :companyId and p.id = :id")
    Optional<TreasuryProfile> findByCompanyIdAndIdForUpdate(
            @Param("companyId") Long companyId,
            @Param("id") Long id
    );

    Optional<TreasuryProfile> findByIdAndStatus(Long id, Integer status);

    Optional<TreasuryProfile> findByIdAndCompanyIdAndStatus(Long id, Long companyId, Integer status);

    /** HSV còn hiệu lực gắn hợp đồng — cùng điều kiện với sumDisbursedLcyByContract để hai số luôn khớp. */
    List<TreasuryProfile> findByCompanyIdAndContractIdAndStatusOrderByEffectiveDateAscIdAsc(
            Long companyId, Long contractId, Integer status);

    /** Σ đã giải ngân thực tế (bản tệ) của mọi hồ sơ vay còn hiệu lực gắn hợp đồng — xem ContractCreditGuard. */
    @Query("""
            select coalesce(sum(tp.totalDisbursedAmountLcy), 0) from TreasuryProfile tp
            where tp.companyId = :cid and tp.contractId = :contractId and tp.status = :status
            """)
    java.math.BigDecimal sumDisbursedLcyByContract(@Param("cid") Long cid,
                                                   @Param("contractId") Long contractId,
                                                   @Param("status") Integer status);

    /** Chỉ lấy contractId (không nạp entity vào persistence context) — dùng trước khi khoá giải ngân. */
    @Query("select tp.contractId from TreasuryProfile tp where tp.id = :id")
    Long findContractIdById(@Param("id") Long id);

    // Khoá theo hợp đồng trong phạm vi transaction: hai lần giải ngân cùng hợp đồng chạy tuần tự,
    // lần sau đọc được số đã giải ngân của lần trước — xem ContractCreditGuard#assertCanDisburse.
    @Query(value = "select pg_advisory_xact_lock(:lockKey)", nativeQuery = true)
    void acquireLock(@Param("lockKey") long lockKey);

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

    @Query(value = "select company_name, address from md_service.erp_company_code where company_id = :cid limit 1", nativeQuery = true)
    List<Object[]> getCompanyInfo(@Param("cid") Long cid);

    @Query(
            value = """
                SELECT
                    tp.id,
                    tp.code,
                    tp.name,
                    tp.cashflow_type_id,
                    tp.contract_id,
                    tp.contract_code,
                    tp.product_type_id,
                    pt.product_type_name AS product_type,
                    tp.effective_date,
                    tp.disbursement_method,
                    tp.term,
                    ti.interest_rate,
                    tp.term_unit,
                    tp.currency_id,
                    c.code AS currency,
                    tp.disbursement_date,
                    tp.exchange_rate_type,
                    tp.exchange_rate_type_id,
                    tp.exchange_rate_id,
                    tp.maturity_date,
                    tp.exchange_rate,
                    tp.description,
                    tp.amount,
                    tp.sob_id,
                    tp.posting_type,
                    tp.tax_id,
                    tp.principal_repayment_cycle,
                    tp.first_principal_payment_date,
                    tp.interest_repayment_cycle,
                    tp.first_interest_payment_date,
                    tp.payment_method,
                    tp.base_days,
                    tp.treasury_type,
                    tp.state,
                    tp.type,
                    tp.document_number,
                    tp.treasury_profile_state,
                    tp.lender_id,
                    CASE
                        WHEN tp.treasury_type = 0
                            THEN lender_vendor.name_vi_pri
                        WHEN tp.treasury_type = 1
                            THEN cc.company_name
                    END AS lender,
                    tp.lender_bank_account,
                    tp.lender_bank,
                    tp.borrower_id,
                    CASE
                        WHEN tp.treasury_type = 0
                            THEN cc.company_name
                        WHEN tp.treasury_type = 1
                            THEN borrower_customer.account_name
                    END AS borrower,
                    tp.borrower_bank_account,
                    tp.borrower_bank,
                    tp.loan_amount_lcy,
                    tp.loan_amount_fcy,
                    tp.total_principal_paid_lcy,
                    tp.total_principal_paid_fcy,
                    tp.remaining_principal_lcy,
                    tp.remaining_principal_fcy,
                    tp.total_interest_lcy,
                    tp.total_interest_fcy,
                    tp.total_interest_paid_lcy,
                    tp.total_interest_paid_fcy,
                    tp.total_penalty_interest_lcy,
                    tp.total_penalty_interest_fcy,
                    tp.total_penalty_interest_paid_lcy,
                    tp.total_penalty_interest_paid_fcy,
                    tp.total_disbursed_amount_lcy,
                    tp.total_disbursed_amount_fcy,
                    tp.limit_amount,
                    tp.balance

                FROM {h-schema}treasury_profile tp
                
                LEFT JOIN md_service.unit c ON c.id = tp.currency_id
                LEFT JOIN md_service.erp_product_type pt ON pt.id = tp.product_type_id
                LEFT JOIN md_service.erp_company_code cc ON cc.company_id = tp.company_id
                LEFT JOIN md_service.vendor lender_vendor ON lender_vendor.id = tp.lender_id AND tp.treasury_type = 0
                LEFT JOIN md_service.crm_customer borrower_customer ON borrower_customer.id = tp.borrower_id AND tp.treasury_type = 1

                LEFT JOIN (
                    SELECT
                        treasury_profile_id,
                        STRING_AGG(
                            CONCAT(interest_rate, '%'),
                            ', ' ORDER BY effective_date
                        ) AS interest_rate
                    FROM {h-schema}treasury_interest
                    WHERE state = 'ACTIVE'
                    GROUP BY treasury_profile_id
                ) ti ON ti.treasury_profile_id = tp.id

                WHERE tp.company_id = :cid
                  AND tp.status = 1
                  AND tp.treasury_profile_state IN (:#{#request.treasuryProfileStates})
                  AND (
                      :#{#request.treasuryProfileCodes == null} = true
                      OR tp.code IN (:#{#request.treasuryProfileCodes})
                  )
                  AND (
                      :#{#request.productTypeIds == null} = true
                      OR tp.product_type_id IN (:#{#request.productTypeIds})
                  )
                  AND (
                      :#{#request.borrowerIds == null} = true
                      OR tp.borrower_id IN (:#{#request.borrowerIds})
                  )
                  AND (
                      :#{#request.lenderIds == null} = true
                      OR tp.lender_id IN (:#{#request.lenderIds})
                  )
                  AND (
                      :#{#request.currencyIds == null} = true
                      OR tp.currency_id IN (:#{#request.currencyIds})
                  )
                  AND (
                      :#{#request.disbursementDateFrom == null} = true
                      OR tp.disbursement_date >= :#{#request.disbursementDateFrom}
                  )
                  AND (
                      :#{#request.disbursementDateTo == null} = true
                      OR tp.disbursement_date <= :#{#request.disbursementDateTo}
                  )
                  AND (
                      :#{#request.maturityDateFrom == null} = true
                      OR tp.maturity_date >= :#{#request.maturityDateFrom}
                  )
                  AND (
                      :#{#request.maturityDateTo == null} = true
                      OR tp.maturity_date <= :#{#request.maturityDateTo}
                  )

                ORDER BY tp.create_date
                """,
            countQuery = """
                SELECT COUNT(*)
                FROM {h-schema}treasury_profile tp
                WHERE tp.company_id = :cid
                  AND tp.status = 1
                  AND tp.treasury_profile_state IN (:#{#request.treasuryProfileStates})
                  AND (
                      :#{#request.treasuryProfileCodes == null} = true
                      OR tp.code IN (:#{#request.treasuryProfileCodes})
                  )
                  AND (
                      :#{#request.productTypeIds == null} = true
                      OR tp.product_type_id IN (:#{#request.productTypeIds})
                  )
                  AND (
                      :#{#request.borrowerIds == null} = true
                      OR tp.borrower_id IN (:#{#request.borrowerIds})
                  )
                  AND (
                      :#{#request.lenderIds == null} = true
                      OR tp.lender_id IN (:#{#request.lenderIds})
                  )
                  AND (
                      :#{#request.currencyIds == null} = true
                      OR tp.currency_id IN (:#{#request.currencyIds})
                  )
                  AND (
                      :#{#request.disbursementDateFrom == null} = true
                      OR tp.disbursement_date >= :#{#request.disbursementDateFrom}
                  )
                  AND (
                      :#{#request.disbursementDateTo == null} = true
                      OR tp.disbursement_date <= :#{#request.disbursementDateTo}
                  )
                  AND (
                      :#{#request.maturityDateFrom == null} = true
                      OR tp.maturity_date >= :#{#request.maturityDateFrom}
                  )
                  AND (
                      :#{#request.maturityDateTo == null} = true
                      OR tp.maturity_date <= :#{#request.maturityDateTo}
                  )
                """,
            nativeQuery = true
    )
    Page<TreasuryProfileReportDTO> getTreasuryProfileSummary(
            @Param("request") TreasuryProfileReportRequest request,
            @Param("cid") Long cid,
            Pageable pageable
    );

    @Query("SELECT tp FROM TreasuryProfile tp WHERE tp.companyId = :companyId " +
           "AND tp.status = 1 " +
           "AND tp.treasuryProfileState = 3 " +
           "AND (tp.state IS NULL OR UPPER(tp.state) NOT IN ('CANCELLED', 'REJECTED')) " +
           "AND tp.disbursementDate IS NOT NULL " +
           "AND (cast(:fromDate as timestamp) IS NULL OR tp.disbursementDate >= :fromDate) " +
           "AND (cast(:toDate as timestamp) IS NULL OR tp.disbursementDate <= :toDate) " +
           "ORDER BY tp.disbursementDate ASC")
    List<TreasuryProfile> findApprovedDisbursementsForForecast(
            @Param("companyId") Long companyId,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate
    );

    List<TreasuryProfile> findByCompanyIdAndStatusAndIdIn(Long companyId, Integer status, Collection<Long> ids);
}

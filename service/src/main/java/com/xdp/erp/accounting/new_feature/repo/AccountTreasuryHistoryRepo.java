package com.xdp.erp.accounting.new_feature.repo;

import com.xdp.erp.accounting.new_feature.model.AccountTreasuryHistory;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AccountTreasuryHistoryRepo extends BaseRepo<AccountTreasuryHistory, Long> {

    Optional<AccountTreasuryHistory> findByCompanyIdAndId(Long cid, Long id);

    Optional<AccountTreasuryHistory> findByCompanyIdAndTreasuryProfileIdAndAccountIdAndPeriodIdAndStatus(
            Long cid, Long treasuryProfileId, Long accountId, Long periodId, Integer status);

    // Postgres transaction-scoped advisory lock: serializes concurrent upsert()/rebuild() writes for the
    // same (cid, treasuryProfileId, accountId) key, preventing the find-then-insert race that can create
    // duplicate active history rows. Mirrors AccountVendorHistoryRepo#acquireLock.
    @Query(value = "select pg_advisory_xact_lock(:lockKey)", nativeQuery = true)
    void acquireLock(@Param("lockKey") long lockKey);

    // Dùng để dựng báo cáo: lấy các dòng history theo profile/account trong tập periodIds cho trước
    // (0 trong periodIds = wildcard/"tất cả"), dùng lấy số dư đầu kỳ của kỳ chứa fromDate và các kỳ trước đó.
    @Query(value = "select h from AccountTreasuryHistory h " +
            "where h.companyId = :companyId " +
            "and (h.treasuryProfileId in :treasuryProfileIds or 0 in :treasuryProfileIds) " +
            "and (h.accountId in :accountIds or 0 in :accountIds) " +
            "and (h.periodId in :periodIds or 0 in :periodIds) " +
            "and h.status = 1")
    List<AccountTreasuryHistory> listByProfileAccountPeriod(
            @Param("companyId") Long cid,
            @Param("treasuryProfileIds") List<Long> treasuryProfileIds,
            @Param("accountIds") List<Long> accountIds,
            @Param("periodIds") List<Long> periodIds
    );

    // Dùng cho rebuild/reconcile: lấy TOÀN BỘ dòng active trong scope accountIds/treasuryProfileIds
    // (0 = wildcard), kể cả các dòng "mồ côi" do periodId từng bị sửa sau đó. Mirror
    // AccountVendorHistoryRepo#findAllForReconcile.
    @Query(value = "select h from AccountTreasuryHistory h " +
            "where h.status = :status and h.companyId = :cid " +
            "and (h.accountId in :accountIds or 0 in :accountIds) " +
            "and (h.treasuryProfileId in :treasuryProfileIds or 0 in :treasuryProfileIds)")
    List<AccountTreasuryHistory> findAllForReconcile(
            @Param("cid") Long cid,
            @Param("accountIds") List<Long> accountIds,
            @Param("treasuryProfileIds") List<Long> treasuryProfileIds,
            @Param("status") Integer status
    );
}

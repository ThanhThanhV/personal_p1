package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.dto.PartnerCurrencyAmountDTO;
import com.xdp.erp.accounting.model.AccountPartnerCurrencyHistory;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface AccountPartnerCurrencyHistoryRepo extends BaseRepo<AccountPartnerCurrencyHistory, Long> {

    // Toàn bộ bản ghi đang hoạt động trong phạm vi tài khoản/đối tượng (0 = tất cả) — dùng khi tính lại.
    @Query(value = "select h from AccountPartnerCurrencyHistory h " +
            "where h.status = 1 and h.companyId = :cid and h.partnerType = :partnerType " +
            "and (h.accountId in :accountIds or 0 in :accountIds) " +
            "and (h.partnerId in :partnerIds or 0 in :partnerIds)")
    List<AccountPartnerCurrencyHistory> findAllForRebuild(
            @Param("cid") Long cid,
            @Param("partnerType") Integer partnerType,
            @Param("accountIds") Collection<Long> accountIds,
            @Param("partnerIds") Collection<Long> partnerIds
    );

    // Bản ghi của các kỳ periodIds — dùng lấy số dư đầu kỳ cho báo cáo. currencyId null = mọi loại tiền.
    @Query(value = "select h from AccountPartnerCurrencyHistory h " +
            "where h.status = 1 and h.companyId = :cid and h.partnerType = :partnerType " +
            "and h.periodId in :periodIds " +
            "and (h.accountId in :accountIds or 0 in :accountIds) " +
            "and (h.partnerId in :partnerIds or 0 in :partnerIds) " +
            "and (:currencyId is null or h.currencyId = :currencyId)")
    List<AccountPartnerCurrencyHistory> findForOpening(
            @Param("cid") Long cid,
            @Param("partnerType") Integer partnerType,
            @Param("periodIds") Collection<Long> periodIds,
            @Param("accountIds") Collection<Long> accountIds,
            @Param("partnerIds") Collection<Long> partnerIds,
            @Param("currencyId") Long currencyId
    );

    // Nguồn AP — cùng điều kiện với ApTransHeaderRepo#listByApUpdateHistory (nguồn của account_vendor_history),
    // thêm loại tiền + nguyên tệ (baseAmount, lấy dấu theo localAmount), cộng dồn sẵn trong SQL.
    @Query(value = "select new com.xdp.erp.accounting.dto.PartnerCurrencyAmountDTO(" +
            "atd.vendorId, atd.accountId, ath.periodId, ath.fromCurrencyId, atd.recordType, " +
            "sum(coalesce(atd.localAmount, 0)), " +
            "sum(case when atd.localAmount < 0 then 0 - abs(coalesce(atd.baseAmount, 0)) else abs(coalesce(atd.baseAmount, 0)) end)) " +
            "from ApTransHeader ath " +
            "inner join ApTransDetails atd on atd.apTransHeaderId = ath.id and atd.status = 1 " +
            "where ath.companyId = :cid " +
            "and ath.status = 1 and ath.transStage = 3 and ath.cancelStatus = 0 " +
            "and atd.accountId in :accountIds " +
            "and (atd.vendorId in :partnerIds or 0 in :partnerIds) " +
            "group by atd.vendorId, atd.accountId, ath.periodId, ath.fromCurrencyId, atd.recordType")
    List<PartnerCurrencyAmountDTO> sumApByCurrency(
            @Param("cid") Long cid,
            @Param("accountIds") Collection<Long> accountIds,
            @Param("partnerIds") Collection<Long> partnerIds
    );

    // Nguồn AR — cùng điều kiện với ArTransHeaderRepo#listByArUpdateHistory (nguồn của account_customer_history).
    @Query(value = "select new com.xdp.erp.accounting.dto.PartnerCurrencyAmountDTO(" +
            "atd.customerId, atd.accountId, ath.periodId, ath.fromCurrencyId, atd.recordType, " +
            "sum(coalesce(atd.localAmount, 0)), " +
            "sum(case when atd.localAmount < 0 then 0 - abs(coalesce(atd.baseAmount, 0)) else abs(coalesce(atd.baseAmount, 0)) end)) " +
            "from ArTransHeader ath " +
            "inner join ArTransDetails atd on atd.arTransHeaderId = ath.id and atd.status = 1 " +
            "where ath.companyId = :cid " +
            "and ath.status = 1 and ath.transStage = 3 and ath.cancelStatus = 0 " +
            "and atd.accountId in :accountIds " +
            "and (atd.customerId in :partnerIds or 0 in :partnerIds) " +
            "group by atd.customerId, atd.accountId, ath.periodId, ath.fromCurrencyId, atd.recordType")
    List<PartnerCurrencyAmountDTO> sumArByCurrency(
            @Param("cid") Long cid,
            @Param("accountIds") Collection<Long> accountIds,
            @Param("partnerIds") Collection<Long> partnerIds
    );
}

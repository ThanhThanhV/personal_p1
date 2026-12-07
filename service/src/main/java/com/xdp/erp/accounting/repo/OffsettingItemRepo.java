package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.dto.reportDetailAccount.DetailAccountDTO;
import com.xdp.erp.accounting.dto.trialBalance.OffSettingItemReportAp;
import com.xdp.erp.accounting.dto.trialBalance.OffSettingItemReportAr;
import com.xdp.erp.accounting.model.OffsettingAccountItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.*;
import java.time.*;
import java.util.*;

public interface OffsettingItemRepo extends JpaRepository<OffsettingAccountItem, Long> {

    List<OffsettingAccountItem> findByCompanyIdAndOffsetHeaderIdAndReferenceDebitIdInAndStatus(Long cid, Long offsetHeaderId, List<Long> refIds, Integer status);

    List<OffsettingAccountItem> findByCompanyIdAndOffsetHeaderIdAndReferenceCreditIdInAndStatus(Long cid, Long offsetHeaderId, List<Long> refIds, Integer status);

    // Tra ngược OffsettingAccountItem theo id của dòng GlTransDetails (dù nó đóng vai debit hay
    // credit trong cặp đối ứng) — dùng để recompute lại localAmount/transactionAmount (abs) sau
    // khi sửa dấu gl_trans_details. Không lọc theo offsetHeaderId vì mục đích ở đây là tìm TẤT CẢ
    // các cặp đối ứng liên quan tới các dòng GL vừa fix, bất kể thuộc offset header nào.
    @Query("select oai from OffsettingAccountItem oai where oai.companyId = :cid and oai.status = 1 " +
            "and (oai.referenceDebitId in :glDetailIds or oai.referenceCreditId in :glDetailIds)")
    List<OffsettingAccountItem> findByCompanyIdAndReferenceGlDetailIdIn(
            @Param("cid") Long cid,
            @Param("glDetailIds") List<Long> glDetailIds
    );

    @Query(value = "select oai from OffsettingAccountItem oai " +
            "inner join OffsettingAccountHeader oah on oai.offsetHeaderId = oah.id " +
            "where oah.offsetStatus = 1 and oai.companyId = :cid and oah.transHeaderId = :transHeaderId")
    List<OffsettingAccountItem> findByOffsettingAccountId(
            @Param("cid") Long cid,
            @Param("transHeaderId") Long transHeaderId
    );

    @Query(value = "select new com.xdp.erp.accounting.dto.reportDetailAccount.DetailAccountDTO(th.id," +
            "th.postingDate, th.docDate, th.documentTypeId, th.printFormatNumber, th.description, oai.localAmount," +
            "oai.creditAcct, oai.debitAcct, th.postingType, oai.referenceCreditId, oai.referenceDebitId, th.funcId) " +
            "from OffsettingAccountItem oai inner join OffsettingAccountHeader oah " +
            "on oai.offsetHeaderId = oah.id inner join GlTransHeader th on oah.transHeaderId = th.id " +
            "where th.companyId = :cid and oah.offsetStatus = 1 " +
            "and th.transactionStage = 3 " +
            "and (cast(:fromDate as timestamp) is null or th.postingDate >= :fromDate) " +
            "and (cast(:toDate as timestamp) is null or th.postingDate <:toDate) " +
            "and (oai.creditAcct = :accountId or oai.debitAcct = :accountId)" +
            "and (-1L = :accountIdOffset or oai.creditAcct = :accountIdOffset or oai.debitAcct = :accountIdOffset)"
    )
    List<DetailAccountDTO> findForReportDetailAccount(
            @Param("cid") Long cid,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate,
            @Param("accountId") Long accountId,
            @Param("accountIdOffset") Long accountIdOffset
    );

    @Query(value = "SELECT NEW com.xdp.erp.accounting.dto.reportDetailAccount.DetailAccountDTO(" +
            "       th.id, th.postingDate, th.docDate, th.documentTypeId, th.printFormatNumber, th.description, " +
            "       oai.localAmount, oai.creditAcct, oai.debitAcct, th.postingType, oai.referenceCreditId, " +
            "       oai.referenceDebitId, th.funcId) " +
            "   FROM OffsettingAccountItem oai " +
            "   INNER JOIN OffsettingAccountHeader oah " +
            "       ON oai.offsetHeaderId = oah.id " +
            "   INNER JOIN GlTransHeader th " +
            "       ON oah.transHeaderId = th.id " +
            "   WHERE th.companyId = :cid AND oah.offsetStatus = 1 " +
            "       AND th.transactionStage = 3 " +
            "and (cast(:fromDate as timestamp) is null or th.postingDate >= :fromDate) " +
            "and (cast(:toDate as timestamp) is null or th.postingDate <:toDate) " +
            "       and (oai.creditAcct IN (:accountIds) OR oai.debitAcct IN (:accountIds)) ")
    Optional<List<DetailAccountDTO>> findForReportDetailAccount(
            @Param("cid") Long cid,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate,
            @Param("accountIds") Set<Long> accountIds
    );

    @Query(value = "select oai from OffsettingAccountItem oai inner join OffsettingAccountHeader oah on oai.offsetHeaderId = oah.id " +
            "inner join GlTransHeader th on oah.transHeaderId = th.id " +
            "where th.companyId = :cid " +
            "and th.postingType <> 2 " +
            "and th.cancelStatus = 0 " +
            "and oah.offsetStatus = 1 " +
            "and th.postingDate >= :startDate and cast(th.postingDate as date) <= cast(:endDate as date) " +
            "and NOT EXISTS(select th2.id from GlTransHeader th2 " +
            "where th2.companyId = :cid and th2.status = 1 and th2.editFromId = th.id and th2.postingType = 2)")
    List<OffsettingAccountItem> findOffsettingAccountInRange(
            @Param("cid") Long cid,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate);


    @Query(value = "select new com.xdp.erp.accounting.dto.trialBalance.OffSettingItemReportAp(" +
            "oi.id," +
            "oi.offsetHeaderId," +
            "oi.debitAcct," +
            "oi.creditAcct," +
            "oi.localAmount," +
            "oi.transactionAmount," +
            "oi.postingType," +
            "oi.referenceDebitId," +
            "oi.referenceCreditId," +
            "ap.documentNumber," +
            "ad.accountId," +
            "ad.vendorId," +
            "ap.description," +
            "ap.postingDate," +
            "ap.docDate," +
            "i.invoiceNumber," +
            "ap.id," +
            "ap.apDocType) " +
            "from ApTransHeader ap " +
            "inner join ApTransDetails ad on ap.id = ad.apTransHeaderId " +
            // gl.companyId = ap.companyId bổ sung vào ON: doc_number+posting_date không unique CÔNG TY
            // (2 công ty khác nhau, hoặc 2 chứng từ khác module cùng cid, có thể trùng số+ngày), khiến
            // join fan-out sang GlTransHeader/OffsettingAccountItem của một chứng từ HOÀN TOÀN không
            // liên quan — số tiền bị gán nhầm sang vendor/document khác (xem PKT-202607-001486).
            "inner join GlTransHeader gl on gl.documentNumber = ap.documentNumber and gl.postingDate = ap.postingDate and gl.companyId = ap.companyId " +
            "inner join OffsettingAccountHeader oh on oh.transHeaderId = gl.id " +
            "inner join OffsettingAccountItem oi on oh.id = oi.offsetHeaderId " +
            "left join Invoice i on i.transHeaderId = ap.id " +
            "where ap.status = 1 and oh.offsetStatus = 1 and " +
            // gl.transactionStage = 3 and gl.cancelStatus = 0: trước đây KHÔNG lọc trạng thái của chính
            // GlTransHeader được join vào (chỉ lọc ap.transStage/ap.cancelStatus của chứng từ AP) — nên
            // 1 chứng từ GL khác đã bị hủy/chưa post nhưng trùng documentNumber+postingDate+companyId
            // với ap vẫn lọt qua join và offsetting item của nó bị gán nhầm sang vendor/document AP này.
            // Mirror điều kiện "chứng từ hợp lệ" mà findForReportDetailAccount/findValidItemsForHistory
            // đã dùng cho gl (th.transactionStage = 3, th.cancelStatus = 0).
            "gl.transactionStage = 3 and gl.cancelStatus = 0 and " +
            "ap.companyId = :cid and " +
            "ap.transStage = 3 and " +
            "ap.cancelStatus = 0 and " +
            "(cast(:fromDate as timestamp) is null or ap.postingDate >= :fromDate) and " +
            "(cast(:toDate as timestamp) is null or ap.postingDate < :toDate) and " +
            "(ad.accountId in :accountIds or 0 in :accountIds) " +
            "group by oi.id, oi.offsetHeaderId, oi.debitAcct, oi.creditAcct, oi.localAmount, oi.transactionAmount, oi.postingType, oi.referenceDebitId, oi.referenceCreditId, ap.documentNumber, ad.accountId, ad.vendorId  ,ap.description, ap.postingDate, ap.docDate,i.invoiceNumber, ap.id, ap.apDocType " +
            "order by ap.postingDate, ap.documentNumber ")
    List<OffSettingItemReportAp> getListReport(
            @Param("cid") Long cid,
            @Param("vendorIds") Set<Long> vendorIds,
            @Param("accountIds") Set<Long> accountIds,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate
    );

    /**
     * Giống hệt getListReport (AP) nhưng trả thêm loại tiền (ap.fromCurrencyId) và lọc theo loại tiền —
     * dùng cho Sổ chi tiết công nợ phải trả theo ngoại tệ.
     * currencyId null = mọi loại tiền; fromDate null = từ đầu (dùng để tính số dư đầu kỳ).
     */
    @Query(value = "select new com.xdp.erp.accounting.dto.trialBalance.OffSettingItemReportAp(" +
            "oi.id," +
            "oi.offsetHeaderId," +
            "oi.debitAcct," +
            "oi.creditAcct," +
            "oi.localAmount," +
            "oi.transactionAmount," +
            "oi.postingType," +
            "oi.referenceDebitId," +
            "oi.referenceCreditId," +
            "ap.documentNumber," +
            "ad.accountId," +
            "ad.vendorId," +
            "ap.description," +
            "ap.postingDate," +
            "ap.docDate," +
            "i.invoiceNumber," +
            "ap.id," +
            "ap.apDocType," +
            "ap.fromCurrencyId) " +
            "from ApTransHeader ap " +
            "inner join ApTransDetails ad on ap.id = ad.apTransHeaderId " +
            "inner join GlTransHeader gl on gl.documentNumber = ap.documentNumber and gl.postingDate = ap.postingDate and gl.companyId = ap.companyId " +
            "inner join OffsettingAccountHeader oh on oh.transHeaderId = gl.id " +
            "inner join OffsettingAccountItem oi on oh.id = oi.offsetHeaderId " +
            "left join Invoice i on i.transHeaderId = ap.id " +
            "where ap.status = 1 and oh.offsetStatus = 1 and " +
            "gl.transactionStage = 3 and gl.cancelStatus = 0 and " +
            "ap.companyId = :cid and " +
            "ap.transStage = 3 and " +
            "ap.cancelStatus = 0 and " +
            "(cast(:fromDate as timestamp) is null or ap.postingDate >= :fromDate) and " +
            "(cast(:toDate as timestamp) is null or ap.postingDate < :toDate) and " +
            "(ad.accountId in :accountIds or 0 in :accountIds) and " +
            "(:currencyId is null or ap.fromCurrencyId = :currencyId) " +
            "group by oi.id, oi.offsetHeaderId, oi.debitAcct, oi.creditAcct, oi.localAmount, oi.transactionAmount, oi.postingType, oi.referenceDebitId, oi.referenceCreditId, ap.documentNumber, ad.accountId, ad.vendorId, ap.description, ap.postingDate, ap.docDate, i.invoiceNumber, ap.id, ap.apDocType, ap.fromCurrencyId " +
            "order by ap.postingDate, ap.documentNumber ")
    List<OffSettingItemReportAp> getListReportByCurrency(
            @Param("cid") Long cid,
            @Param("accountIds") Set<Long> accountIds,
            @Param("currencyId") Long currencyId,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate
    );


    @Query(value = "select new com.xdp.erp.accounting.dto.trialBalance.OffSettingItemReportAr(" +
            "oi.id," +
            "oi.offsetHeaderId," +
            "oi.debitAcct," +
            "oi.creditAcct," +
            "oi.localAmount," +
            "oi.transactionAmount," +
            "oi.postingType," +
            "oi.referenceDebitId," +
            "oi.referenceCreditId," +
            "ar.documentNumber," +
            "ad.accountId," +
            "ad.customerId," +
            "ar.description," +
            "ar.postingDate," +
            "ar.docDate," +
            "i.invoiceNumber," +
            "ar.id," +
            "ar.arDocType) " +
            "from ArTransHeader ar " +
            "inner join ArTransDetails ad on ar.id = ad.arTransHeaderId " +
            // Mirror fix của getListReport (AP) phía trên — xem chú thích ở đó.
            "inner join GlTransHeader gl on gl.documentNumber = ar.documentNumber and gl.postingDate = ar.postingDate and gl.companyId = ar.companyId " +
            "inner join OffsettingAccountHeader oh on oh.transHeaderId = gl.id " +
            "inner join OffsettingAccountItem oi on oh.id = oi.offsetHeaderId " +
            "left join Invoice i on i.transHeaderId = ar.id " +
            "where " +
            // Mirror fix của getListReport (AP) phía trên — xem chú thích ở đó.
            "gl.transactionStage = 3 and gl.cancelStatus = 0 and " +
            "ar.companyId = :cid and " +
            "(ar.fiscalYearId in :fiscalYearIds or 0 in :fiscalYearIds) and " +
            "ar.transStage = 3 and " +
            "ar.cancelStatus = 0 and " +
            "(cast(:fromDate as timestamp) is null or ar.postingDate >= :fromDate) and" +
            "(cast(:toDate as timestamp) is null or ar.postingDate < :toDate) and " +
            "(ad.accountId in :accountIds or 0 in :accountIds) " +
            "group by oi.id, oi.offsetHeaderId, oi.debitAcct, oi.creditAcct, oi.localAmount, oi.transactionAmount, oi.postingType, oi.referenceDebitId, oi.referenceCreditId, ar.documentNumber, ad.accountId, ad.customerId  ,ar.description, ar.postingDate, ar.docDate,i.invoiceNumber, ar.id, ar.arDocType " +
            "order by ar.postingDate, ar.documentNumber ")
    List<OffSettingItemReportAr> getListReportAr(
            @Param("cid") Long cid,
            @Param("customerIds") HashSet<Long> customerIds,
            @Param("accountIds") HashSet<Long> accountIds,
            @Param("fiscalYearIds") List<Long> fiscalYearIds,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate
    );

    /**
     * Phiên bản tối ưu của getListReportAr dành cho Biên bản đối chiếu công nợ khách hàng:
     * lọc ad.customerId trực tiếp ở tầng SQL, bỏ left join Invoice và order by không cần thiết.
     */
    @Query(value = "select new com.xdp.erp.accounting.dto.trialBalance.OffSettingItemReportAr(" +
            "oi.id," +
            "oi.offsetHeaderId," +
            "oi.debitAcct," +
            "oi.creditAcct," +
            "oi.localAmount," +
            "oi.transactionAmount," +
            "oi.postingType," +
            "oi.referenceDebitId," +
            "oi.referenceCreditId," +
            "ar.documentNumber," +
            "ad.accountId," +
            "ad.customerId," +
            "ar.description," +
            "ar.postingDate," +
            "ar.docDate," +
            "ar.id," +
            "ar.arDocType) " +
            "from ArTransHeader ar " +
            "inner join ArTransDetails ad on ar.id = ad.arTransHeaderId " +
            "inner join GlTransHeader gl on gl.documentNumber = ar.documentNumber and gl.postingDate = ar.postingDate and gl.companyId = ar.companyId " +
            "inner join OffsettingAccountHeader oh on oh.transHeaderId = gl.id " +
            "inner join OffsettingAccountItem oi on oh.id = oi.offsetHeaderId " +
            "where " +
            "gl.transactionStage = 3 and gl.cancelStatus = 0 and " +
            "ar.companyId = :cid and " +
            "(ar.fiscalYearId in :fiscalYearIds or 0 in :fiscalYearIds) and " +
            "ar.transStage = 3 and " +
            "ar.cancelStatus = 0 and " +
            "(cast(:fromDate as timestamp) is null or ar.postingDate >= :fromDate) and " +
            "(cast(:toDate as timestamp) is null or ar.postingDate < :toDate) and " +
            "(ad.customerId in :customerIds or 0 in :customerIds) and " +
            "(ad.accountId in :accountIds or 0 in :accountIds) " +
            "group by oi.id, oi.offsetHeaderId, oi.debitAcct, oi.creditAcct, oi.localAmount, oi.transactionAmount, oi.postingType, oi.referenceDebitId, oi.referenceCreditId, ar.documentNumber, ad.accountId, ad.customerId, ar.description, ar.postingDate, ar.docDate, ar.id, ar.arDocType")
    List<OffSettingItemReportAr> getListReportArByCustomers(
            @Param("cid") Long cid,
            @Param("customerIds") Set<Long> customerIds,
            @Param("accountIds") Set<Long> accountIds,
            @Param("fiscalYearIds") List<Long> fiscalYearIds,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate
    );

    /**
     * Giống hệt getListReportAr (cùng điều kiện chứng từ AR/GL đã duyệt, không hủy) nhưng trả thêm loại tiền
     * (ar.fromCurrencyId) và lọc theo loại tiền — dùng cho Sổ chi tiết công nợ phải thu theo ngoại tệ.
     * currencyId null = mọi loại tiền; fromDate null = từ đầu (dùng để tính số dư đầu kỳ).
     */
    @Query(value = "select new com.xdp.erp.accounting.dto.trialBalance.OffSettingItemReportAr(" +
            "oi.id," +
            "oi.offsetHeaderId," +
            "oi.debitAcct," +
            "oi.creditAcct," +
            "oi.localAmount," +
            "oi.transactionAmount," +
            "oi.postingType," +
            "oi.referenceDebitId," +
            "oi.referenceCreditId," +
            "ar.documentNumber," +
            "ad.accountId," +
            "ad.customerId," +
            "ar.description," +
            "ar.postingDate," +
            "ar.docDate," +
            "i.invoiceNumber," +
            "ar.id," +
            "ar.arDocType," +
            "ar.fromCurrencyId) " +
            "from ArTransHeader ar " +
            "inner join ArTransDetails ad on ar.id = ad.arTransHeaderId " +
            "inner join GlTransHeader gl on gl.documentNumber = ar.documentNumber and gl.postingDate = ar.postingDate and gl.companyId = ar.companyId " +
            "inner join OffsettingAccountHeader oh on oh.transHeaderId = gl.id " +
            "inner join OffsettingAccountItem oi on oh.id = oi.offsetHeaderId " +
            "left join Invoice i on i.transHeaderId = ar.id " +
            "where " +
            "gl.transactionStage = 3 and gl.cancelStatus = 0 and " +
            "ar.companyId = :cid and " +
            "(ar.fiscalYearId in :fiscalYearIds or 0 in :fiscalYearIds) and " +
            "ar.transStage = 3 and " +
            "ar.cancelStatus = 0 and " +
            "(cast(:fromDate as timestamp) is null or ar.postingDate >= :fromDate) and " +
            "(cast(:toDate as timestamp) is null or ar.postingDate < :toDate) and " +
            "(ad.accountId in :accountIds or 0 in :accountIds) and " +
            "(:currencyId is null or ar.fromCurrencyId = :currencyId) " +
            "group by oi.id, oi.offsetHeaderId, oi.debitAcct, oi.creditAcct, oi.localAmount, oi.transactionAmount, oi.postingType, oi.referenceDebitId, oi.referenceCreditId, ar.documentNumber, ad.accountId, ad.customerId, ar.description, ar.postingDate, ar.docDate, i.invoiceNumber, ar.id, ar.arDocType, ar.fromCurrencyId " +
            "order by ar.postingDate, ar.documentNumber ")
    List<OffSettingItemReportAr> getListReportArByCurrency(
            @Param("cid") Long cid,
            @Param("accountIds") HashSet<Long> accountIds,
            @Param("fiscalYearIds") List<Long> fiscalYearIds,
            @Param("currencyId") Long currencyId,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate
    );

    @Query(value = "select new com.xdp.erp.accounting.dto.reportDetailAccount.DetailAccountDTO(th.id," +
            "th.postingDate, th.docDate, th.documentTypeId, th.printFormatNumber, th.description, oai.localAmount," +
            "oai.creditAcct, oai.debitAcct, th.postingType, oai.referenceCreditId, oai.referenceDebitId, th.funcId) " +
            "from OffsettingAccountItem oai inner join OffsettingAccountHeader oah " +
            "on (oai.offsetHeaderId = oah.id and oah.offsetStatus = 1) inner join GlTransHeader th on oah.transHeaderId = th.id " +
            "where th.companyId = :cid and oah.offsetStatus = 1 " +
            "and th.transactionStage = 3 " +
            "and (cast(:fromDate as timestamp) is null or th.postingDate >= :fromDate) " +
            "and (cast(:toDate as timestamp) is null or th.postingDate <:toDate) " +
            "and (oai.creditAcct in :accountId or oai.debitAcct in :accountId) order by th.postingDate asc, th.docDate asc"
    )
    List<DetailAccountDTO> findForReportDetailInAccount(
            @Param("cid") Long cid,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate,
            @Param("accountId") List<Long> accountId
    );

    @Query(value = "select new com.xdp.erp.accounting.dto.reportDetailAccount.DetailAccountDTO(th.id," +
            "th.postingDate, th.docDate, th.documentTypeId, th.documentNumber, th.description, oai.localAmount, th.exchangeRate, " +
            "oai.creditAcct, oai.debitAcct, th.postingType, oai.referenceCreditId, oai.referenceDebitId, th.funcId) " +
            "from OffsettingAccountItem oai inner join OffsettingAccountHeader oah " +
            "on oai.offsetHeaderId = oah.id inner join GlTransHeader th on oah.transHeaderId = th.id " +
            "where th.companyId = :cid and oah.offsetStatus = 1 " +
            "and th.transactionStage = 3 " +
            "and th.cancelStatus = 0 " +
            "and (th.currencyId = :currencyId or -1 = :currencyId) " +
            "and (cast(:fromDate as timestamp) is null or th.postingDate >= :fromDate) " +
            "and (cast(:toDate as timestamp) is null or th.postingDate <:toDate) " +
            "and (oai.creditAcct in :accountId or oai.debitAcct in :accountId) order by th.postingDate asc, th.docDate asc"
    )
    List<DetailAccountDTO> findForReportDetailInAccountV2(
            @Param("cid") Long cid,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate,
            @Param("accountId") List<Long> accountId,
            @Param("currencyId") Long currencyId
    );

    @Query(value = "select new com.xdp.erp.accounting.dto.reportDetailAccount.DetailAccountDTO(th.id," +
            "th.postingDate, th.docDate, th.documentTypeId, th.printFormatNumber, th.description, oai.localAmount," +
            "oai.creditAcct, oai.debitAcct, th.postingType, oai.referenceCreditId, oai.referenceDebitId, th.funcId, " +
            "case " +
            " when aptd.vendorId = aptd2.vendorId then true " +
            " when aptd.vendorId != aptd2.vendorId then false " +
            " else false " +
            "end," +
            "case " +
            "   when artd.customerId = artd2.customerId then true " +
            "   when artd.customerId != artd2.customerId then false " +
            "   else false " +
            "end,oai.id)" +
            "from OffsettingAccountItem oai " +
            "inner join OffsettingAccountHeader oah on oai.offsetHeaderId = oah.id " +
            "inner join GlTransHeader th on oah.transHeaderId = th.id " +
            "left join ApTransDetails aptd on aptd.id = oai.referenceCreditId " +
            "left join ApTransDetails aptd2 on aptd2.id = oai.referenceDebitId " +
            "left join ArTransDetails artd on artd.id = oai.referenceCreditId " +
            "left join ArTransDetails artd2 on artd2.id = oai.referenceDebitId " +
            "where th.companyId = :cid and oah.offsetStatus = 1 " +
            "and th.transactionStage = 3 " +
            "and th.id in :listTransHeaderId ")
    List<DetailAccountDTO> getListForGLGeneralLedger(@Param("cid") Long cid, @Param("listTransHeaderId") List<Long> listTransHeaderId);

    @Query("SELECT oai FROM OffsettingAccountItem oai " +
            "LEFT JOIN OffsettingAccountHeader oah on oai.offsetHeaderId=oah.id " +
            "WHERE oah.transHeaderId = :id AND oai.companyId = :cid AND oai.status=:status ")
    List<OffsettingAccountItem> findAllByTransHeaderIdAndCompanyIdAndStatus(@Param("id") Long id, @Param("cid") Long cid,@Param("status") int entityActive);

    @Query("SELECT oai " +
            "   FROM OffsettingAccountItem oai " +
            "   JOIN OffsettingAccountHeader oah ON oai.offsetHeaderId = oah.id " +
            "   JOIN GlTransHeader gth ON gth.id = oah.transHeaderId " +
            "   WHERE oai.companyId = :cid AND oah.companyId = :cid AND gth.companyId = :cid " +
            "       AND gth.funcId = :funcId " +
            "       AND oai.status = :status ")
    Optional<List<OffsettingAccountItem>> findDataForPrintAPAR(@Param("cid") Long cid,
                                                               @Param("funcId") Long funcId,
                                                               @Param("status") int status);

    @Query("""
    SELECT
        oai.debitAcct,
        oai.creditAcct,
        SUM(oai.localAmount)
    FROM OffsettingAccountItem oai
    INNER JOIN OffsettingAccountHeader oah ON oai.offsetHeaderId = oah.id
    INNER JOIN GlTransHeader th ON oah.transHeaderId = th.id
    WHERE th.companyId = :cid
      AND th.transactionStage = 3
      AND th.cancelStatus = 0
      AND oah.offsetStatus = 1
      AND th.postingDate BETWEEN :fromDate AND :toDate
      AND (
            oai.debitAcct IN :accountIds
            OR oai.creditAcct IN :accountIds
          )
    GROUP BY oai.debitAcct, oai.creditAcct
""")
    List<Object[]> getRawDataWithIds(
            @Param("cid") Long cid,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate,
            @Param("accountIds") List<Long> accountIds
    );


    // --- Queries bổ sung cho luồng tổng hợp số dư ---

    List<OffsettingAccountItem> findByCompanyIdAndPeriodIdAndFiscalYearIdAndStatus(
            Long companyId, Long periodId, Long fiscalYearId, Integer status);

    /**
     * Lấy các OffsettingAccountItem hợp lệ để tổng hợp vào history:
     *   - oah.offsetStatus = 1  : đã tách đối ứng (bỏ qua gỡ tách = 0)
     *   - th.cancelStatus IN (0, 3) : chứng từ bình thường / điều chỉnh (bỏ qua hủy = 1, bị hủy = 2),
     *     đồng nhất với các báo cáo (ReportDetailAccount, AccountBalance, TrialBalance)
     */
    @Query("SELECT oai FROM OffsettingAccountItem oai " +
            "JOIN OffsettingAccountHeader oah ON oai.offsetHeaderId = oah.id " +
            "JOIN GlTransHeader th ON oah.transHeaderId = th.id " +
            "WHERE oai.companyId = :cid " +
            "AND oai.periodId = :periodId " +
            "AND oai.fiscalYearId = :fiscalYearId " +
            "AND oai.status = :status " +
            "AND oah.offsetStatus = 1 " +
            "AND th.companyId = :cid " +
            "AND th.status = :status " +
            "AND th.transactionStage = 3 " +
            "AND th.cancelStatus IN (0, 3)")
    List<OffsettingAccountItem> findValidItemsForHistory(
            @Param("cid") Long cid,
            @Param("periodId") Long periodId,
            @Param("fiscalYearId") Long fiscalYearId,
            @Param("status") Integer status);

    /**
     * Same eligibility rule as {@link #findValidItemsForHistory}, but across ALL periods for a given
     * account scope (debitAcct or creditAcct in :accountIds; 0 = wildcard/"all"). Used by the
     * rebuild/reconcile endpoint to find orphaned OffsettingAccountHistory rows left over from a
     * since-corrected periodId/fiscalYearId on OffsettingAccountItem.
     */
    @Query("SELECT oai FROM OffsettingAccountItem oai " +
            "JOIN OffsettingAccountHeader oah ON oai.offsetHeaderId = oah.id " +
            "JOIN GlTransHeader th ON oah.transHeaderId = th.id " +
            "WHERE oai.companyId = :cid " +
            "AND oai.status = :status " +
            "AND oah.offsetStatus = 1 " +
            "AND th.companyId = :cid " +
            "AND th.status = :status " +
            "AND th.transactionStage = 3 " +
            "AND th.cancelStatus IN (0, 3) " +
            "AND (oai.debitAcct in :accountIds or oai.creditAcct in :accountIds or 0 in :accountIds)")
    List<OffsettingAccountItem> findValidItemsForReconcile(
            @Param("cid") Long cid,
            @Param("accountIds") List<Long> accountIds,
            @Param("status") Integer status);

    @Query("SELECT DISTINCT o.companyId FROM OffsettingAccountItem o " +
            "WHERE o.status = :status AND o.periodId IS NOT NULL AND o.fiscalYearId IS NOT NULL")
    List<Long> findDistinctCompanyIds(@Param("status") Integer status);

    @Query("SELECT DISTINCT o.companyId FROM OffsettingAccountItem o " +
            "WHERE o.status = :status AND o.periodId IS NULL AND o.fiscalYearId IS NULL")
    List<Long> findDistinctCompanyIdsV2(@Param("status") Integer status);

    @Query("SELECT DISTINCT o.fiscalYearId, o.periodId FROM OffsettingAccountItem o " +
            "WHERE o.companyId = :cid AND o.status = :status " +
            "AND o.periodId IS NOT NULL AND o.fiscalYearId IS NOT NULL")
    List<Object[]> findDistinctFiscalYearAndPeriodByCompanyId(
            @Param("cid") Long cid, @Param("status") Integer status);

    /**
     * Tìm các nhóm (companyId, fiscalYearId, periodId) có postingDate trong khoảng [startDate, endDate).
     * Dùng cho Job chỉ xử lý tháng trước.
     */
    @Query("SELECT DISTINCT o.companyId, o.fiscalYearId, o.periodId FROM OffsettingAccountItem o " +
            "WHERE o.status = :status " +
            "AND o.periodId IS NOT NULL AND o.fiscalYearId IS NOT NULL " +
            "AND o.postingDate >= :startDate AND o.postingDate < :endDate")
    List<Object[]> findDistinctGroupsByPostingDateRange(
            @Param("status") Integer status,
            @Param("startDate") Date startDate,
            @Param("endDate") Date endDate);

    /**
     * Lấy các OffsettingAccountItem chưa được map các trường mới (periodId, fiscalYearId,
     * postingDate, partnerType, partnerId) cùng với GlTransHeader tương ứng.
     * Dùng cho Backfill Job.
     */
    @Query("SELECT oai, gl FROM OffsettingAccountItem oai " +
            "JOIN OffsettingAccountHeader oah ON oai.offsetHeaderId = oah.id " +
            "JOIN GlTransHeader gl ON oah.transHeaderId = gl.id " +
            "WHERE oai.companyId = :cid AND oai.status = :status " +
            "AND (oai.periodId IS NULL OR oai.fiscalYearId IS NULL OR oai.postingDate IS NULL)")
    List<Object[]> findItemsWithGlNeedingBackfill(
            @Param("cid") Long cid, @Param("status") Integer status);

    /**
     * Dùng cho getBalanceByDateRange:
     * Lấy các item có debitAcct hoặc creditAcct nằm trong accountIds,
     * thuộc kỳ chỉ định và postingDate trong [fromDate, toDate].
     */
    @Query("SELECT o FROM OffsettingAccountItem o " +
            "WHERE o.companyId = :cid " +
            "AND o.periodId = :periodId " +
            "AND (o.debitAcct IN :accountIds OR o.creditAcct IN :accountIds) " +
            "AND o.postingDate >= :fromDate AND o.postingDate <= :toDate " +
            "AND o.status = :status")
    List<OffsettingAccountItem> findByCompanyIdAndPeriodIdAndAccountIdsInAndDateRange(
            @Param("cid") Long cid,
            @Param("periodId") Long periodId,
            @Param("accountIds") List<Long> accountIds,
            @Param("fromDate") Date fromDate,
            @Param("toDate") Date toDate,
            @Param("status") Integer status);
}

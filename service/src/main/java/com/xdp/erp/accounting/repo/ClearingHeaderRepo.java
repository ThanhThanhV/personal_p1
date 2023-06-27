package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.dto.ClearingDocDTO;
import com.xdp.erp.accounting.model.ArTransHeader;
import com.xdp.erp.accounting.model.ClearingHeader;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface ClearingHeaderRepo extends BaseRepo<ClearingHeader, Long> {

    Optional<ClearingHeader> findByCompanyIdAndId(long cid, Long id);

//    List<ClearingHeader> findByTransStage(Integer stage);

//    Long countByCompanyIdAndIdLessThanEqual(long cid, Long id);
//
//    Long countByCompanyIdAndSalePersonIdInAndStatus(Long cid, List<Long> salePersonIds, Integer status);
//
//    Long countByCompanyIdAndExchangeRateIdInAndStatus(Long cid, List<Long> exchangeRateIds, Integer status);

    @Query(value = "select clh.id as clearingHeaderId " +
            ", cld.id as clearingDetailsId " +
            ", cld.clearingStatus as clearingStatus " +
            ", clh.documentNumber as documentNumber " +
            ", clh.postingDate as postingDate " +
            ", cld.recordType as recordType " +
            ", cld.accountId as accountId " +
            ", cld.documentNumberHeader as documentNumberHeader " +
            ", cld.dueDate as dueDate " +
            ", cld.customerId as customerId " +
            ", cld.vendorId as vendorId " +
            ", clh.customerId as customerIdHeader " +
            ", cld.baseAmount as baseAmount " +
            ", cld.localAmount as localAmount " +
            ", cld.description as description " +
            ", clh.exchangeRateId as exchangeRateId " +
            " from ArTransHeader clh " +
            " inner join ArTransDetails cld on cld.arTransHeaderId = clh.id " +
            " and (clh.customerId in :customerIds or 0 in :customerIds) " +
            " and (cld.customerId in :customerIds or 0 in :customerIds) " +
//            " and (cld.accountId in :accountIds or 0 in :accountIds) " +
//            " and cld.clearingStatus in :clearingStatus or -1 = :clearingStatus " +
            " where cld.companyId = :companyId " +
            " and (cld.accountId in :accountIds or 0 in :accountIds) " +
            " and (cld.clearingStatus in :clearingStatus or -1 = :clearingStatus) " +
            " and (clh.fromCurrencyId = :currencyId or 0 = :currencyId) " +
            " and clh.status = 1" +
            " and clh.transStage = 3" +
            " and (cld.recordType = :recordType or 0 = :recordType)" +
            " and cld.status = 1" +
            " and ((COALESCE(:toDate, '#') = '#') or (clh.postingDate < :toDate))" +
            " and ((COALESCE(:toDate, '#') = '#') or (clh.postingDate >= :fromDate))"
    )
    List<Map<String, Object>> listByCustomerId(
            @Param("companyId") Long cid
            , @Param("customerIds") List<Long> customerIds
            , @Param("accountIds") List<Long> accountIds
            , @Param("clearingStatus") Integer clearingStatus
            , @Param("currencyId") Long currencyId
            , @Param("fromDate") Date fromDate
            , @Param("toDate") Date toDate
            , @Param("recordType") Integer recordType
    );

    @Query(value = "select clh.id as clearingHeaderId " +
            ", cld.id as clearingDetailsId " +
            ", cld.clearingStatus as clearingStatus " +
            ", clh.documentNumber as documentNumber " +
            ", clh.postingDate as postingDate " +
            ", cld.recordType as recordType " +
            ", cld.accountId as accountId " +
            ", cld.documentNumberHeader as documentNumberHeader " +
            ", cld.dueDate as dueDate " +
            ", cld.customerId as customerId " +
            ", cld.vendorId as vendorId " +
            ", clh.vendorId as vendorIdHeader " +
            ", cld.baseAmount as baseAmount " +
            ", cld.localAmount as localAmount " +
            ", cld.description as description " +
            ", clh.exchangeRateId as exchangeRateId " +
            " from ApTransHeader clh " +
            " inner join ApTransDetails cld on cld.apTransHeaderId = clh.id " +
            " and (clh.vendorId in :vendorIds or 0 in :vendorIds) " +
            " and (cld.vendorId in :vendorIds or 0 in :vendorIds) " +
//            " and (cld.accountId in :accountIds or 0 in :accountIds) " +
//            " and cld.clearingStatus in :clearingStatus or 0 = :clearingStatus " +
            " where cld.companyId = :companyId " +
            " and (cld.accountId in :accountIds or 0 in :accountIds) " +
            " and (cld.clearingStatus in :clearingStatus or -1 = :clearingStatus) " +
            " and (clh.fromCurrencyId = :currencyId or 0 = :currencyId) " +
            " and clh.status = 1" +
            " and clh.transStage = 3" +
            " and (cld.recordType = :recordType or 0 = :recordType)" +
            " and cld.status = 1" +
            " and ((COALESCE(:toDate, '#') = '#') or (clh.postingDate < :toDate))" +
            " and ((COALESCE(:toDate, '#') = '#') or (clh.postingDate >= :fromDate))"
    )
    List<Map<String, Object>> listByVendorId(
            @Param("companyId") Long cid
            , @Param("vendorIds") List<Long> vendorIds
            , @Param("accountIds") List<Long> accountIds
            , @Param("clearingStatus") Integer clearingStatus
            , @Param("currencyId") Long currencyId
            , @Param("fromDate") Date fromDate
            , @Param("toDate") Date toDate
            , @Param("recordType") Integer recordType
    );
}
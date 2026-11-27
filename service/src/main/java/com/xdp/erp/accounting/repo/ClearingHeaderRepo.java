package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.dto.ClearingDocDTO;
import com.xdp.erp.accounting.model.ArTransHeader;
import com.xdp.erp.accounting.model.ClearingHeader;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface ClearingHeaderRepo extends BaseRepo<ClearingHeader, Long> {

    Optional<ClearingHeader> findByCompanyIdAndId(long cid, Long id);

    @Query(value = """
        select clh.id as clearingHeaderId,
               cld.id as clearingDetailsId,
               cld.clearingStatus as clearingStatus,
               clh.documentNumber as documentNumber,
               clh.postingDate as postingDate,
               cld.recordType as recordType,
               cld.accountId as accountId,
               cld.documentNumberHeader as documentNumberHeader,
               cld.dueDate as dueDate,
               cld.customerId as customerId,
               cld.vendorId as vendorId,
               clh.customerId as customerIdHeader,
               cld.baseAmount as baseAmount,
               cld.localAmount as localAmount,
               cld.description as description,
               clh.exchangeRateId as exchangeRateId,
               clh.fromCurrencyId as fromCurrencyId
        from ArTransHeader clh
        inner join ArTransDetails cld
            on cld.arTransHeaderId = clh.id
        where cld.companyId = :companyId
          and (0 in :customerIds or clh.customerId in :customerIds)
          and (0 in :customerIds or cld.customerId in :customerIds)
          and (0 in :accountIds or cld.accountId in :accountIds)
          and (:clearingStatus = -1 or cld.clearingStatus = :clearingStatus)
          and (:currencyId = 0 or clh.fromCurrencyId = :currencyId)
          and clh.status = 1
          and clh.transStage = 3
          and (:recordType = 0 or cld.recordType = :recordType)
          and cld.status = 1
          and (:toDate is null or clh.postingDate < :toDate)
          and (:fromDate is null or clh.postingDate >= :fromDate)
          and (
                :search is null
                or :search = ''
                or lower(concat(coalesce(clh.documentNumber, ''), coalesce(clh.description, '')))
                   like lower(concat('%', :search, '%'))
          )
        """)
    List<Map<String, Object>> listByCustomerId(
            @Param("companyId") Long cid,
            @Param("search") String search,
            @Param("customerIds") List<Long> customerIds,
            @Param("accountIds") List<Long> accountIds,
            @Param("clearingStatus") Integer clearingStatus,
            @Param("currencyId") Long currencyId,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate,
            @Param("recordType") Integer recordType
    );

    @Query(value = """
        select clh.id as clearingHeaderId,
               cld.id as clearingDetailsId,
               cld.clearingStatus as clearingStatus,
               clh.documentNumber as documentNumber,
               clh.postingDate as postingDate,
               cld.recordType as recordType,
               cld.accountId as accountId,
               cld.documentNumberHeader as documentNumberHeader,
               cld.dueDate as dueDate,
               cld.customerId as customerId,
               cld.vendorId as vendorId,
               clh.vendorId as vendorIdHeader,
               cld.baseAmount as baseAmount,
               cld.localAmount as localAmount,
               cld.description as description,
               clh.exchangeRateId as exchangeRateId,
               clh.fromCurrencyId as fromCurrencyId
        from ApTransHeader clh
        inner join ApTransDetails cld
            on cld.apTransHeaderId = clh.id
        where cld.companyId = :companyId
          and (0 in :vendorIds or clh.vendorId in :vendorIds)
          and (0 in :accountIds or cld.accountId in :accountIds)
          and (:clearingStatus = -1 or cld.clearingStatus = :clearingStatus)
          and (:currencyId = 0 or clh.fromCurrencyId = :currencyId)
          and clh.status = 1
          and clh.transStage = 3
          and (:recordType = 0 or cld.recordType = :recordType)
          and cld.status = 1
          and (:toDate is null or clh.postingDate < :toDate)
          and (:fromDate is null or clh.postingDate >= :fromDate)
          and (
                :search is null
                or :search = ''
                or lower(concat(coalesce(clh.documentNumber, ''), coalesce(clh.description, '')))
                   like lower(concat('%', :search, '%'))
          )
        """)
    List<Map<String, Object>> listByVendorId(
            @Param("companyId") Long cid,
            @Param("search") String search,
            @Param("vendorIds") List<Long> vendorIds,
            @Param("accountIds") List<Long> accountIds,
            @Param("clearingStatus") Integer clearingStatus,
            @Param("currencyId") Long currencyId,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate,
            @Param("recordType") Integer recordType
    );


    @Query(value = """
            select clh.id as clearingHeaderId,
                   cld.id as clearingDetailsId,
                   cld.clearingStatus as clearingStatus,
                   clh.documentNumber as documentNumber,
                   clh.postingDate as postingDate,
                   cld.recordType as recordType,
                   cld.accountId as accountId,
                   cld.documentNumberHeader as documentNumberHeader,
                   cld.dueDate as dueDate,
                   cld.customerId as customerId,
                   cld.vendorId as vendorId,
                   clh.customerId as customerIdHeader,
                   cld.baseAmount as baseAmount,
                   cld.localAmount as localAmount,
                   cld.description as description,
                   clh.exchangeRateId as exchangeRateId,
                   clh.fromCurrencyId as fromCurrencyId,
                   clh.arDocType as arDocType,
                   cld.referenceItemId as referenceItemId
            from ArTransHeader clh
            join ArTransDetails cld on cld.arTransHeaderId = clh.id
            where cld.companyId = :companyId

              and (0 in :customerIds or cld.customerId in :customerIds)
              and (0 in :accountIds or cld.accountId in :accountIds)
              and (0 in :currencyIds or clh.fromCurrencyId in :currencyIds)

              and (:clearingStatus = -1 or cld.clearingStatus = :clearingStatus)

              and clh.status = 1
              and clh.transStage = 3
              and (:recordType = 0 or cld.recordType = :recordType)
              and cld.status = 1

              and (cast(:fromDate as timestamp) is null or clh.postingDate >= :fromDate)
              and (cast(:toDate as timestamp) is null or clh.postingDate < :toDate)

              and (
                    cast(:search as string) is null
                    or cast(:search as string) = ''
                    or lower(concat(coalesce(clh.documentNumber,''), coalesce(clh.description,'')))
                       like lower(concat('%', cast(:search as string), '%'))
              )
            """)
    List<Map<String, Object>> searchByCustomerId(
            @Param("companyId") Long cid
            , @Param("search") String search
            , @Param("customerIds") List<Long> customerIds
            , @Param("accountIds") List<Long> accountIds
            , @Param("clearingStatus") Integer clearingStatus
            , @Param("currencyIds") List<Long> currencyIds
            , @Param("fromDate") Instant fromDate
            , @Param("toDate") Instant toDate
            , @Param("recordType") Integer recordType
    );

    @Query(value = """
        select clh.id as clearingHeaderId,
               cld.id as clearingDetailsId,
               cld.clearingStatus as clearingStatus,
               clh.documentNumber as documentNumber,
               clh.postingDate as postingDate,
               cld.recordType as recordType,
               cld.accountId as accountId,
               cld.documentNumberHeader as documentNumberHeader,
               cld.dueDate as dueDate,
               cld.customerId as customerId,
               cld.vendorId as vendorId,
               clh.vendorId as vendorIdHeader,
               cld.baseAmount as baseAmount,
               cld.localAmount as localAmount,
               cld.description as description,
               clh.exchangeRateId as exchangeRateId,
               clh.fromCurrencyId as fromCurrencyId,
               clh.apDocType as apDocType,
               cld.referenceItemId as referenceItemId
        from ApTransHeader clh
        join ApTransDetails cld on cld.apTransHeaderId = clh.id
        where cld.companyId = :companyId

          and (0 in :vendorIds or cld.vendorId in :vendorIds)

          and (0 in :accountIds or cld.accountId in :accountIds)

          and (:clearingStatus = -1 or cld.clearingStatus = :clearingStatus)

          and (0 in :currencyIds or clh.fromCurrencyId in :currencyIds)

          and clh.status = 1
          and clh.transStage = 3

          and (:recordType = 0 or cld.recordType = :recordType)
          and cld.status = 1

          and (cast(:toDate as timestamp) is null or clh.postingDate < :toDate)
          and (cast(:fromDate as timestamp) is null or clh.postingDate >= :fromDate)

          and (
                cast(:search as string) is null
                or cast(:search as string) = ''
                or lower(concat(coalesce(clh.documentNumber,''), coalesce(clh.description,'')))
                   like lower(concat('%', cast(:search as string), '%'))
          )
        """)
    List<Map<String, Object>> searchByVendorId(
            @Param("companyId") Long cid
            , @Param("search") String search
            , @Param("vendorIds") List<Long> vendorIds
            , @Param("accountIds") List<Long> accountIds
            , @Param("clearingStatus") Integer clearingStatus
            , @Param("currencyIds") List<Long> currencyIds
            , @Param("fromDate") Instant fromDate
            , @Param("toDate") Instant toDate
            , @Param("recordType") Integer recordType
    );


}
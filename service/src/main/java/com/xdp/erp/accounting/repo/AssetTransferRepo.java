package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.AssetTransfer;
import com.xdp.lib.repo.BaseRepo;
import lombok.NonNull;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface AssetTransferRepo extends BaseRepo<AssetTransfer, Long> {

    Optional<AssetTransfer> findByCompanyIdAndId(long cid, Long id);

    @Query(value = " select ath.id as id " +
            ", ath.status as status  " +
            ", ath.createBy as createBy  " +
            ", ath.updateBy as updateBy  " +
            ", ath.modifiedDate as modifiedDate  " +
            ", ath.createDate as createDate  " +
            ", ath.documentNumber as documentNumber  " +
            ", ath.transferDate as transferDate  " +
            ", ath.assetId as assetId  " +
            ", ath.assetGroupId as assetGroupId  " +
            ", ath.srcEmployeeId as srcEmployeeId  " +
            ", ath.destEmployeeId as destEmployeeId  " +
            ", ath.srcOrgId as srcOrgId  " +
            ", ath.destOrgId as destOrgId  " +
            ", ath.reason as reason  " +
            ", ath.documentTypeId as documentTypeId  " +
            ", ath.transactionHeaderStage as transactionHeaderStage  " +
            " from AssetTransfer ath " +
            " where ath.status = 1 " +
            " and ath.companyId = :companyId" +
            " and (ath.assetId in (:assetIds) or 0 in (:assetIds)) " +
            " and (ath.assetGroupId in (:assetGroupIds) or 0 in (:assetGroupIds)) " +
            " and (cast(:fromTransferDate as timestamp) is null or ath.transferDate >= :fromTransferDate)" +
            " and (cast(:toTransferDate as timestamp) is null or ath.transferDate < :toTransferDate)" +
            " and (lower(concat(coalesce(ath.documentNumber,''), coalesce(ath.reason,'')))" +
            " like lower(concat('%',:search,'%')) or coalesce(:search, '#') = '#')"
    )
    Page<Map<String, Object>> search(
            @Param("companyId") Long cid
            , @Param("search") String search
            , @Param("assetIds") List<Long> assetIds
            , @Param("assetGroupIds") List<Long> assetGroupIds
            , @Param("fromTransferDate") Instant fromTransferDate
            , @Param("toTransferDate") Instant toTransferDate
            , Pageable pageable
    );

    @Query(value = " select ath.id as id " +
            ", ath.status as status  " +
            ", ath.createBy as createBy  " +
            ", ath.updateBy as updateBy  " +
            ", ath.modifiedDate as modifiedDate  " +
            ", ath.createDate as createDate  " +
            ", ath.documentNumber as documentNumber  " +
            ", ath.transferDate as transferDate  " +
            ", ath.assetId as assetId  " +
            ", ath.assetGroupId as assetGroupId  " +
            ", ath.srcEmployeeId as srcEmployeeId  " +
            ", ath.destEmployeeId as destEmployeeId  " +
            ", ath.srcOrgId as srcOrgId  " +
            ", ath.destOrgId as destOrgId  " +
            ", ath.reason as reason  " +
            " from AssetTransfer ath " +
            " where ath.status = 1 " +
            " and ath.companyId = :companyId"

    )
    List<Map<String, Object>> list(
            @Param("companyId") Long cid
    );

    Optional<AssetTransfer> findByIdAndCompanyIdAndStatus(@NonNull Long headerId, Long transactionHeaderId, int entityActive);
}

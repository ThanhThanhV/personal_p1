package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.EREAccountingDeclaration;
import com.xdp.erp.accounting.model.PrePayment;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public interface EREAccountingDeclarationRepo extends BaseRepo<EREAccountingDeclaration, Long> {
    Optional<EREAccountingDeclaration> findByCompanyIdAndId(long cid, Long id);

    Optional<EREAccountingDeclaration> findByCompanyIdAndIdAndStatus(long cid, Long id, Integer status);

    Optional<EREAccountingDeclaration> findByCompanyIdAndAccDeclarationCodeIgnoreCaseAndStatus(Long cid, String AccDeclaration, Integer status);

    @Query(value = "select t1" +
            " from EREAccountingDeclaration t1" +
            " where (t1.companyId = :companyId) " +
            " and (t1.status = 1) " )
    List<EREAccountingDeclaration> listAll(
            @Param("companyId") Long companyId);

    @Query(value = "select t1.id as id" +
            ",t1.accDeclarationCode as accDeclarationCode" +
            ",t1.accDeclarationName as accDeclarationName" +
            ",t1.coaId as coaId" +
            ",t1.postingAccountId as postingAccountId" +
            ",t1.reEvaluateAccountId as reEvaluateAccountId" +
            ",t1.exchangeRateTypeId as exchangeRateTypeId" +
            ",t1.description as description" +
            ",t1.status as status" +
            ",t1.createDate as createDate" +
            ",t1.createBy as createBy" +
            ",t1.updateBy as updateBy" +
            ",t1.modifiedDate as modifiedDate" +
            " from EREAccountingDeclaration t1 " +
            " where (t1.companyId = :companyId)" +
            " and (lower(concat(coalesce(t1.accDeclarationCode,''), coalesce(t1.accDeclarationName,'')))" +
            " like lower(concat('%',:search,'%')) or coalesce(:search, '#') = '#')"
    )
    Page<Map<String, Object>> search(
            @Param("companyId") Long companyId
            ,@Param("search") String search
            , Pageable pageable );

    @Query(value = "select t1.id as id" +
            ",t1.accDeclarationCode as accDeclarationCode" +
            ",t1.accDeclarationName as accDeclarationName" +
            ",t1.coaId as coaId" +
            ",t1.postingAccountId as postingAccountId" +
            ",t1.reEvaluateAccountId as reEvaluateAccountId" +
            ",t1.exchangeRateTypeId as exchangeRateTypeId" +
            ",t1.description as description" +
            ",t1.status as status" +
            ",t1.createDate as createDate" +
            ",t1.createBy as createBy" +
            ",t1.updateBy as updateBy" +
            ",t1.modifiedDate as modifiedDate" +
            " from EREAccountingDeclaration t1" +
            " inner join ExRateEvaluate t2 on t1.id = t2.accountingDeclarationId" +
            " where" +
            " (t1.id = :id) " +
            " and (t2.exRateEvaluateStage <> 3) " +
            " and (t1.companyId = :companyId) " +
            " and (t2.status = 1) " +
            " and (t1.status = 1) "
    )
    List<Map<String, Object>>  validUsingExRateEvaluate(
            @Param("companyId") Long cid,
            @Param("id") Long id);

    @Query(value = "select case when count(t1) > 0 then true else false end from EREAccountingDeclaration t1 " +
            "where t1.companyId = :cid and t1.coaId = :coaId and t1.status = :status")
    Boolean existsByCoaId(
            @Param("cid") Long cid,
            @Param("coaId") Long coaId,
            @Param("status") Integer status);

    @Query(value = "select t1.id as id" +
            ",t1.accDeclarationCode as accDeclarationCode" +
            ",t1.accDeclarationName as accDeclarationName" +
            ",t1.coaId as coaId" +
            ",t1.postingAccountId as postingAccountId" +
            ",t1.reEvaluateAccountId as reEvaluateAccountId" +
            ",t1.exchangeRateTypeId as exchangeRateTypeId" +
            ",t1.description as description" +
            ",t1.status as status" +
            ",t1.createDate as createDate" +
            ",t1.createBy as createBy" +
            ",t1.updateBy as updateBy" +
            ",t1.modifiedDate as modifiedDate" +
            " from EREAccountingDeclaration t1 " +
            "WHERE t1.companyId = :cid AND t1.id IN :ids order by t1.id asc " )

    List<Map<String,Object>> findAllByCompanyIdAndIds(
            @Param("cid") Long cid,
            @Param("ids") List<Long> ids);

//    @Query(value = "select  * from erp_md_service.account_chart tt  where tt.company_id=:cid ",nativeQuery = true)
//    List<Map<String,Object>> findAllCOAByCompanyId(@Param("cid") Long cid);
//
//    @Query(value = "select  * from erp_md_service.account tt  where tt.company_id=:cid ",nativeQuery = true)
//    List<Map<String,Object>> findAllAccountByCompanyId(@Param("cid") Long cid);

    @Query(value = "SELECT ad FROM EREAccountingDeclaration ad " +
            "   WHERE ad.companyId = :cid " +
            "       AND ad.id IN (:ids) " +
            "   ORDER BY ad.createDate ASC")
    Optional<List<EREAccountingDeclaration>> findAllByCompanyIdAndIdIn(@Param("cid") Long cid,
                                                                       @Param("ids") Set<Long> ids);

}

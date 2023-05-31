package com.xdp.erp.accounting.repo;



import com.xdp.erp.accounting.model.EREAccountingDeclaration;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import javax.persistence.Column;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface EREAccountingDeclarationRepo extends BaseRepo<EREAccountingDeclaration, Long> {
    Optional<EREAccountingDeclaration> findByCompanyIdAndId(long cid, Long id);

    Optional<EREAccountingDeclaration> findByCompanyIdAndAccDeclarationCodeAndStatus(Long cid, String AccDeclaration, Integer status);

//    @Query(value = "select " +
//            " t1.accDeclarationCode as accDeclarationCode" +
//            ",t1.accDeclarationName as accDeclarationName" +
//            ",t1.coaId as coaId" +
//            ",t1.postingAccountId as postingAccountId" +
//            ",t1.exchangeRateTypeId as exchangeRateTypeId" +
//            ",t1.description as description" +
//            " from EREAccountingDeclaration t1" +
//            " where (t1.companyId = :companyId) " +
//            " and (t1.status = 1) " )
//    List<Map<String, Object>> listAll(
//            @Param("companyId") Long companyId);

    @Query(value = "select t1.id as id" +
            ",t1.accDeclarationCode as accDeclarationCode" +
            ",t1.accDeclarationName as accDeclarationName" +
            ",t1.coaId as coaId" +
            ",t1.postingAccountId as postingAccountId" +
            ",t1.exchangeRateTypeId as exchangeRateTypeId" +
            ",t1.description as description" +
            ",t1.createDate as createDate" +
            ",t1.createBy as createBy" +
            ",t1.updateBy as updateBy" +
            ",t1.modifiedDate as modifiedDate" +
            " from EREAccountingDeclaration t1 " +
            " where (t1.companyId = :companyId)" +
            " and (lower(concat(coalesce(t1.accDeclarationCode,''), coalesce(t1.accDeclarationName,'')))" +
            " like lower(concat('%',:search,'%')) or coalesce(:search, '#') = '#')"
    )
    Page<List<Map<String, Object>>> search(
            @Param("companyId") Long companyId
            ,@Param("search") String search
            , Pageable pageable );
}

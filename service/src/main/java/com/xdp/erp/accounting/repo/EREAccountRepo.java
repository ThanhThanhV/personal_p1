package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.EREAccount;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface EREAccountRepo extends BaseRepo<EREAccount, Long> {

    List<EREAccount> findByCompanyIdAndAccountingDeclarationIdAndStatus(Long cid, Long AccountingDeclarationId, Integer status);

    Optional<EREAccount> findByCompanyIdAndAccountingDeclarationIdAndAccountIdAndStatus(long cid, Long accountingDeclarationId, Long accountId, Integer status);

    @Query(value = "select t1" +
            " from EREAccount t1 " +
            " where (t1.companyId = :companyId)" +
            " and t1.status = 1 " +
            " and t1.accountingDeclarationId = :accountingDeclarationId " +
            " and t1.accountId not in :inactiveAccountId "
    )
    List<EREAccount> getEREAccountToInactive(
            @Param("companyId") Long companyId,
            @Param("accountingDeclarationId") Long id,
            @Param("inactiveAccountId") ArrayList<Long> inactiveAccountId
    );


    @Query(value = "select t1" +
            " from EREAccount t1 " +
            " where (t1.companyId = :companyId)" +
            " and t1.status = 1 " +
            " and t1.accountId in :listAccountId "
    )
    List<EREAccount> validCreateEREAccount(
            @Param("companyId") Long companyId,
            @Param("listAccountId") ArrayList<Long> listAccountId
    );

    @Query(value = "select t1" +
            " from EREAccount t1 " +
            " where (t1.companyId = :companyId)" +
            " and t1.status = 1 " +
            " and t1.accountingDeclarationId != :accountingDeclarationId " +
            " and t1.accountId in :listAccountId "
    )
    List<EREAccount> validUpdateEREAccount(
            @Param("companyId") Long companyId,
            @Param("accountingDeclarationId") Long accountingDeclarationId,
            @Param("listAccountId") ArrayList<Long> listAccountId
    );

    @Query(value = "select t1" +
            " from EREAccount t1 " +
            " where (t1.companyId = :companyId)" +
            " and t1.status = 1 " +
            " and t1.accountingDeclarationId = :accountingDeclarationId "
    )
    List<EREAccount> getListEREAccount(
            @Param("companyId") Long companyId,
            @Param("accountingDeclarationId") Long accountingDeclarationId
    );

    @Query(value = "select a.accountingDeclarationId as accountingDeclarationId ,a.accountId as accountId from EREAccount a where a.companyId=:cid")
    List<Map<String,Object>> findAllByCompanyId(@Param("cid") Long cid);

    @Query(value = "SELECT ea FROM EREAccount ea WHERE ea.companyId = :cid ")
    Optional<List<EREAccount>> getDataByCompanyId(@Param("cid") Long cid);

}


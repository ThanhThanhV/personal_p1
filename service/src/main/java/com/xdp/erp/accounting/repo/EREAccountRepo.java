package com.xdp.erp.accounting.repo;
import com.xdp.erp.accounting.dto.EREAccountDTO;
import com.xdp.erp.accounting.model.EREAccount;
import com.xdp.erp.accounting.model.ERERate;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import javax.persistence.Column;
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
            " and (t1.id <> :id or coalesce(:id, -1) = -1)" +
            " and t1.accountId in :accountId "

    )
    List<EREAccount> validEREAccount(
            @Param("companyId") Long companyId,
            @Param("id") Long id,
            @Param("accountId") ArrayList<Long> accountId
    );

}


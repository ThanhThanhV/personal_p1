package com.xdp.erp.accounting.new_feature.repo;


import com.xdp.erp.accounting.new_feature.model.ErpContractBalance;
import com.xdp.lib.repo.BaseRepo;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ErpContractBalanceRepo extends BaseRepo<ErpContractBalance, Long> {

    ErpContractBalance findByCompanyIdAndContractId(Long companyId, Long contractId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from ErpContractBalance b where b.companyId = :companyId and b.contractId = :contractId")
    Optional<ErpContractBalance> findByCompanyIdAndContractIdForUpdate(
            @Param("companyId") Long companyId,
            @Param("contractId") Long contractId
    );
}

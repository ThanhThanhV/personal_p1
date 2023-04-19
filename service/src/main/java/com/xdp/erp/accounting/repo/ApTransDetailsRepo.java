package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.ApTransDetails;
import com.xdp.erp.accounting.model.ArTransDetails;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ApTransDetailsRepo extends BaseRepo<ApTransDetails, Long> {

    Optional<ApTransDetails> findByCompanyIdAndId(long cid, Long id);

    List<ApTransDetails> findAllByCompanyIdAndApTransHeaderIdAndStatus(Long cid, Long apTransHeaderId, Integer status);

    List<ApTransDetails> findAllByCompanyIdAndApTransHeaderIdAndAccountIdNotInAndStatus(Long cid, Long arTransId,
                                                                                        List<Long> accountIds, Integer status);

    List<ApTransDetails> findAllByCompanyIdAndApTransHeaderIdAndAccountIdInAndStatus(Long cid, Long arTransId,
                                                                                     List<Long> accountIds, Integer status);

    @Query(value = "select a " +
            " from ApTransDetails a " +
            " where (a.companyId = :companyId) " +
            " and (a.status = :status or -1 = :status) "
    )
    List<ApTransDetails> getAll(
            @Param("companyId") Long cid
            , @Param("status") Integer status
    );

    @Query(value = "select a " +
            " from ApTransDetails a " +
            " where (a.companyId = :companyId) " +
            " and (a.contraStatus = :contraStatus or -1 = :contraStatus) "
    )
    List<ApTransDetails> listByContraStatus(
            @Param("companyId") Long cid
            ,@Param("contraStatus") Integer contraStatus);
}

package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.CarryForwardItem;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CarryForwardItemRepo extends BaseRepo<CarryForwardItem, Long> {

    List<CarryForwardItem> findByCompanyIdAndCarryForwardIdAndStatus(Long cid, Long id, Integer status);

    List<CarryForwardItem> findByCompanyIdAndCarryForwardIdAndStatusOrderBySequenceAsc(Long cid, Long id, Integer status);

    List<CarryForwardItem> findByCompanyIdAndAndCarryForwardIdAndSequenceAndStatus(Long cid, Long id, Integer sequence, Integer status);

    @Query(value = "select count(*) " +
            "from CarryForwardItem cfi " +
            "where cfi.companyId = :cid and (cfi.accountIdSender = :accountId or cfi.accountIdReceiver = :accountId)"
    )
    Long findByCompanyIdAndAccountId(@Param("cid") Long cid, @Param("accountId") Long accountId);
}


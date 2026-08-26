package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.CoElementDetail;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CoElementDetailRepo extends BaseRepo<CoElementDetail, Long> {

    Optional<CoElementDetail> findByCompanyIdAndId(long cid, Long id);
    Optional<CoElementDetail> findByCompanyIdAndAndCoElementId(long cid, Long id);
    Optional<List<CoElementDetail>> findByCompanyIdAndTransactionItemIdIn(long cid, List<Long> itemId);
    Optional<List<CoElementDetail>> findByCompanyIdAndSegmentIdAndTransactionItemIdInAndStatus(long cid, Long segmentId, List<Long> id, int status);

    Optional<List<CoElementDetail>> findByCompanyIdAndCoElementIdAndTypeAndStatus(long cid, Long coElementId, String type, Integer status);
    Optional<List<CoElementDetail>> findByCompanyIdAndCoElementIdInAndType(long cid, List<Long> coElementIds, String type);
    Optional<List<CoElementDetail>> findByCompanyIdAndCoElementIdInAndStatusAndType(long cid, List<Long> coElementId, Integer status, String type);
    Optional<List<CoElementDetail>> findByCompanyIdAndCoElementIdInAndStatus(long cid, List<Long> coElementId, Integer status);

    void deleteByTransactionItemId(Long transactionItemId);

}

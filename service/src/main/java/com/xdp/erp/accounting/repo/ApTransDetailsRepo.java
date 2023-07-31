package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.ApTransDetails;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.*;

public interface ApTransDetailsRepo extends BaseRepo<ApTransDetails, Long> {

    Optional<ApTransDetails> findByCompanyIdAndId(long cid, Long id);
    Optional<ApTransDetails> findByCompanyIdAndApTransHeaderIdAndIndexItemAndStatus(Long cid, Long id, Integer index, Integer status);
    List<ApTransDetails> findByCompanyIdAndIdIn(long cid, Set<Long> ids);
    List<ApTransDetails> findByCompanyIdAndAccountIdInAndClearingStatus(long cid, List<Long> accountIds, Integer clearingStatus);

    List<ApTransDetails> findByCompanyIdAndAccountIdAndApTransHeaderIdAndClearingStatus(long cid, Long accountId, Long apTransHeaderId, Integer clearingStatus);

    List<ApTransDetails> findAllByCompanyIdAndApTransHeaderIdAndStatus(Long cid, Long apTransHeaderId, Integer status);

    List<ApTransDetails> findAllByCompanyIdAndApTransHeaderIdAndAccountIdInAndStatus(Long cid, Long apTransId,
                                                                                        List<Long> accountIds, Integer status);

    List<ApTransDetails> findAllByCompanyIdAndApTransHeaderIdInAndAccountIdInAndStatus(Long cid, List<Long> apTransIds,
                                                                                     List<Long> accountIds, Integer status);

    List<ApTransDetails> findAllByCompanyIdAndVendorIdInAndAccountIdInAndStatus(
            Long cid, HashSet<Long> vendorIds, HashSet<Long> accountIds, Integer status);

    List<ApTransDetails> findAllByCompanyIdAndApTransHeaderIdAndAccountIdInAndStatusAndClearingStatus(Long cid, Long apTransId,
                                                                                     List<Long> accountIds, Integer status, Integer clearingStatus);
    List<ApTransDetails> findAllByCompanyIdAndApTransHeaderIdAndAccountIdInAndStatusAndBlockStatus(Long cid, Long apTransId,
                                                                                                      List<Long> accountIds, Integer status, Integer clearingStatus);
    List<ApTransDetails> findAllByCompanyIdAndApTransHeaderIdAndAccountIdInAndStatusAndBlockStatusAndClearingStatusAndVendorId
            (Long cid
            , Long apTransId
            , List<Long> accountIds
            , Integer status
            , Integer blockStatus
            , Integer clearingStatus
            , Long vendorId
            );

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
            " and (a.clearingStatus = :clearingStatus or -1 = :clearingStatus) "
    )
    List<ApTransDetails> listByClearingStatus(
            @Param("companyId") Long cid
            ,@Param("clearingStatus") Integer clearingStatus);

    @Query(value = "select a " +
            " from ApTransDetails a " +
            " where a.status = 1 and a.companyId = :cid " +
            " and a.vendorId = :vendorId")
    List<ApTransDetails> findAllByCidAndVendorId(Long cid, Long vendorId);

    @Query(value = "select t1" +
            " from ApTransDetails t1 " +
            " where (t1.companyId = :companyId)" +
            " and t1.status = 1 " +
            " and t1.apTransHeaderId = :apTransHeaderId " +
            " and t1.id not in :inactiveIds "
    )
    List<ApTransDetails> getInactiveApdetails(
            @Param("companyId") Long companyId,
            @Param("apTransHeaderId") Long apTransHeaderId,
            @Param("inactiveIds") ArrayList<Long> inactiveIds
    );

    @Query(value = "select atd from ApTransDetails atd where atd.companyId = :cid and atd.status = 1 and atd.id in :referenceItemIds")
    List<ApTransDetails> findApTransDetailByIds(Long cid, Set<Long> referenceItemIds);
}

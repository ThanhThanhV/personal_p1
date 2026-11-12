package com.xdp.bidv.repo;

import com.xdp.bidv.model.BidvBalanceTransaction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;

@Repository
public interface BidvBalanceTransactionRepo
        extends JpaRepository<BidvBalanceTransaction, Long> {

    String POOL_COLUMNS = "b.id as id, " +
            "b.transDate as transDate, " +
            "b.transTime as transTime, " +
            "b.accountNo as accountNo, " +
            "b.dorc as dorc, " +
            "b.currency as currency, " +
            "b.amount as amount, " +
            "b.remark as remark, " +
            "b.refNo as refNo, " +
            "b.seq as seq, " +
            "b.frAccName as frAccName, " +
            "b.frAccNo as frAccNo, " +
            "b.frBankName as frBankName, " +
            "b.toAccName as toAccName, " +
            "b.toAccNo as toAccNo, " +
            "b.toBankName as toBankName, " +
            "b.treasuryPaymentId as treasuryPaymentId, " +
            "b.source as source, " +
            "tp.documentNumber as treasuryDocumentNumber, " +
            "tp.treasuryType as treasuryType ";

    // Chi tiết: thêm các cột còn lại của bảng, danh sách pool không cần nên không lấy cho nhẹ
    String DETAIL_EXTRA_COLUMNS = ", b.logId as logId, " +
            "b.businessDate as businessDate, " +
            "b.endBal as endBal, " +
            "b.channelRef as channelRef, " +
            "b.channelId as channelId, " +
            "b.transCode as transCode, " +
            "b.va as va, " +
            "b.frBankCode as frBankCode, " +
            "b.toBankCode as toBankCode, " +
            "b.ext1 as ext1, " +
            "b.ext2 as ext2, " +
            "b.ext3 as ext3, " +
            "b.ext4 as ext4, " +
            "b.ext5 as ext5, " +
            "b.statusTrans as statusTrans, " +
            "b.duplicated as duplicated, " +
            "b.rawData as rawData, " +
            "b.createDate as createDate, " +
            "b.modifiedDate as modifiedDate, " +
            "b.companyId as companyId, " +
            "b.createBy as createBy, " +
            "b.updateBy as updateBy, " +
            "b.status as status, " +
            "b.version as version ";

    String POOL_FROM ="FROM BidvBalanceTransaction b " +
            "LEFT JOIN TreasuryPayment tp ON tp.id = b.treasuryPaymentId ";

    String POOL_FILTER = "WHERE b.companyId = :companyId " +
            "AND (CAST(:dorc AS string) IS NULL OR b.dorc = :dorc) " +
            "AND (:mapped = -1 " +
            "     OR (:mapped = 0 AND b.treasuryPaymentId IS NULL) " +
            "     OR (:mapped = 1 AND b.treasuryPaymentId IS NOT NULL)) " +
            "AND (CAST(:search AS string) IS NULL OR :search = '' OR :search = '#' " +
            "     OR LOWER(b.remark) LIKE LOWER(CONCAT('%', :search, '%')) " +
            "     OR LOWER(b.refNo) LIKE LOWER(CONCAT('%', :search, '%')) " +
            "     OR LOWER(b.accountNo) LIKE LOWER(CONCAT('%', :search, '%')) " +
            "     OR LOWER(b.frAccName) LIKE LOWER(CONCAT('%', :search, '%')) " +
            "     OR LOWER(b.toAccName) LIKE LOWER(CONCAT('%', :search, '%'))) ";

    boolean existsByCompanyIdAndAccountNoAndRefNoAndSeq(
            Long companyId,
            String accountNo,
            String refNo,
            String seq
    );

    Optional<BidvBalanceTransaction> findByIdAndCompanyId(Long id, Long companyId);

    /**
     * Dùng khi dòng import không có seq. Không so riêng số tham chiếu vì BIDV dùng chung một refNo
     * cho nhiều giao dịch (VD: tiền chuyển và phí chuyển khác seq), nên so thêm loại, số tiền và ngày.
     */
    boolean existsByCompanyIdAndAccountNoAndRefNoAndDorcAndAmountAndTransDate(
            Long companyId, String accountNo, String refNo, String dorc, BigDecimal amount, String transDate);

    /**
     * Dòng đã import (chưa có seq) khớp với giao dịch BIDV vừa đẩy về, để cập nhật thay vì tạo dòng trùng.
     */
    Optional<BidvBalanceTransaction> findFirstByCompanyIdAndAccountNoAndRefNoAndDorcAndAmountAndTransDateAndSeqIsNullAndSourceOrderByIdAsc(
            Long companyId, String accountNo, String refNo, String dorc, BigDecimal amount, String transDate, String source);

    /**
     * Danh sách pool, mới nhất trước (id là snowflake nên tăng theo thời gian).
     *
     * @param mapped -1 = tất cả, 0 = chưa liên kết, 1 = đã liên kết
     */
    @Query(value = "SELECT " + POOL_COLUMNS + POOL_FROM + POOL_FILTER + "ORDER BY b.id DESC",
            countQuery = "SELECT COUNT(b.id) FROM BidvBalanceTransaction b " + POOL_FILTER)
    Page<Map<String, Object>> searchPool(@Param("companyId") Long companyId,
                                         @Param("search") String search,
                                         @Param("dorc") String dorc,
                                         @Param("mapped") Integer mapped,
                                         Pageable pageable);

    /**
     * Đếm số giao dịch đã liên kết (treasuryPaymentId có giá trị) và chưa liên kết (treasuryPaymentId NULL)
     * theo cùng bộ lọc với danh sách pool. Truyền mapped = -1 để đếm cả hai nhóm.
     */
    @Query("SELECT " +
            "COALESCE(SUM(CASE WHEN b.treasuryPaymentId IS NOT NULL THEN 1 ELSE 0 END), 0) AS totalMapped, " +
            "COALESCE(SUM(CASE WHEN b.treasuryPaymentId IS NULL THEN 1 ELSE 0 END), 0) AS totalUnmapped " +
            "FROM BidvBalanceTransaction b " + POOL_FILTER)
    Map<String, Object> countPoolByMapped(@Param("companyId") Long companyId,
                                          @Param("search") String search,
                                          @Param("dorc") String dorc,
                                          @Param("mapped") Integer mapped);

    @Query("SELECT " + POOL_COLUMNS + DETAIL_EXTRA_COLUMNS + POOL_FROM + "WHERE b.companyId = :companyId AND b.id = :id")
    Optional<Map<String, Object>> findPoolDetail(@Param("companyId") Long companyId, @Param("id") Long id);

    @Query("SELECT b.id FROM BidvBalanceTransaction b " +
            "WHERE b.companyId = :companyId AND b.treasuryPaymentId = :treasuryPaymentId")
    Optional<Long> findIdByTreasuryPaymentId(@Param("companyId") Long companyId,
                                             @Param("treasuryPaymentId") Long treasuryPaymentId);

    /**
     * Chỉ cập nhật khi giao dịch chưa được liên kết, để hai người cùng chọn thì chỉ một người thành công.
     *
     * @return số dòng cập nhật; 0 nghĩa là giao dịch đã được liên kết trước đó
     */
    @Modifying
    @Query("UPDATE BidvBalanceTransaction b SET b.treasuryPaymentId = :treasuryPaymentId " +
            "WHERE b.id = :id AND b.companyId = :companyId AND b.treasuryPaymentId IS NULL")
    int linkIfAvailable(@Param("companyId") Long companyId,
                        @Param("id") Long id,
                        @Param("treasuryPaymentId") Long treasuryPaymentId);

    @Modifying
    @Query("UPDATE BidvBalanceTransaction b SET b.treasuryPaymentId = NULL " +
            "WHERE b.companyId = :companyId AND b.treasuryPaymentId = :treasuryPaymentId")
    int unlinkByTreasuryPaymentId(@Param("companyId") Long companyId,
                                  @Param("treasuryPaymentId") Long treasuryPaymentId);
}

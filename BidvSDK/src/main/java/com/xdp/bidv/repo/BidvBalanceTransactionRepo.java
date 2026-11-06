package com.xdp.bidv.repo;

import com.xdp.bidv.model.BidvBalanceTransaction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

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
            "tp.documentNumber as treasuryDocumentNumber, " +
            "tp.treasuryType as treasuryType ";

    String POOL_FROM = "FROM BidvBalanceTransaction b " +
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

    @Query("SELECT " + POOL_COLUMNS + POOL_FROM + "WHERE b.companyId = :companyId AND b.id = :id")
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

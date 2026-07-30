package com.xdp.bidv.model;

import com.xdp.erp.accounting.share.dto.XDPBasePersistModel;
import com.xdp.lib.annotation.IdSnowflake;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(
        name = "bidv_h2h_inbound_log"
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BidvH2hInboundLog extends XDPBasePersistModel<Long> {

    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;

    /**
     * REQUESTID BIDV gửi lên
     */
    @Column(length = 200)
    private String requestId;

    /**
     * Mã ngân hàng
     * VD: BIDV
     */
    @Column(length = 50)
    private String bankCode;

    /**
     * Authorization đã mask
     */
    @Column(length = 500)
    private String authorizationMasked;

    /**
     * Dữ liệu encrypted BIDV gửi
     */
    @Column(columnDefinition = "TEXT")
    private String encryptedData;

    /**
     * Dữ liệu sau giải mã
     */

    @Column(columnDefinition = "TEXT")
    private String decryptedData;

    /**
     * RECEIVED
     * DECRYPTED
     * SUCCESS
     * FAILED
     */
    @Column
    private String statusLog;

    /**
     * Nội dung lỗi nếu có
     */
    @Column(columnDefinition = "TEXT")
    private String errorMessage;
}
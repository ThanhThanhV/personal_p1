package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.dto.TreasuryDetailsDTO;
import com.xdp.erp.md.share.base.XDPBasePersistModel;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.GenericGenerator;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "treasury_details")
@EqualsAndHashCode(callSuper = false)
public class TreasuryDetails extends XDPBasePersistModel<Long> {
    @Id
    @GenericGenerator(name = "id",strategy = "com.xdp.lib.generator.SnowflakeId")
    @GeneratedValue(generator = "id")
    private Long id;
    private Long treasuryHeaderId;  // id của treasury header
    private Long accountId;  // tài khoản
    private String description;  // mô tả
    private Integer recordType;  // loại bản ghi (1: nợ, 2: có)
    private BigDecimal transactionAmount;
    private BigDecimal localAmount;
    private BigDecimal baseAmount;
    private Long referenceItemId; // id tham chiếu đến bảng khác (nếu có)
    private Boolean isAuto;
    private Integer indexItem;

    public static TreasuryDetails of (Long cid, String uid, TreasuryDetailsDTO request) {
        return TreasuryDetails.builder()
                .id(request.getId())
                .companyId(cid)
                .createBy(uid)
                .updateBy(uid)
                .createDate(new Date())
                .modifiedDate(new Date())
                .treasuryHeaderId(request.getTreasuryHeaderId())
                .accountId(request.getAccountId())
                .description(request.getDescription())
                .recordType(request.getRecordType())
                .transactionAmount(request.getTransactionAmount())
                .localAmount(request.getLocalAmount())
                .baseAmount(request.getBaseAmount())
                .isAuto(request.getIsAuto())
                .indexItem(request.getIndexItem())
                .referenceItemId(request.getReferenceItemId())
                .build();
    }

    public static TreasuryDetailsDTO toDTO(TreasuryDetails entity) {
        return TreasuryDetailsDTO.builder()
                .id(entity.getId())
                .treasuryHeaderId(entity.getTreasuryHeaderId())
                .accountId(entity.getAccountId())
                .description(entity.getDescription())
                .recordType(entity.getRecordType())
                .transactionAmount(entity.getTransactionAmount())
                .localAmount(entity.getLocalAmount())
                .baseAmount(entity.getBaseAmount())
                .isAuto(entity.getIsAuto())
                .indexItem(entity.getIndexItem())
                .referenceItemId(entity.getReferenceItemId())
                .build();
    }

    public static List<TreasuryDetailsDTO> toDTOList(List<TreasuryDetails> entities) {
        return entities.stream().map(TreasuryDetails::toDTO).toList();
    }
}

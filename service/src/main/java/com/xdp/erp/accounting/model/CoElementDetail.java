package com.xdp.erp.accounting.model;

import com.xdp.erp.md.share.base.XDPBasePersistModel;
import com.xdp.erp.md.share.dto.CoElementDetailDTO;
import com.xdp.erp.md.share.dto.GlTransDetailsSegmentDTO;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.GenericGenerator;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class CoElementDetail extends XDPBasePersistModel<Long> {
    @Id
    @GenericGenerator(name = "id",strategy = "com.xdp.lib.generator.SnowflakeId")
    @GeneratedValue(generator = "id")
    private Long id;

    @Column
    private Long transactionItemId;

    @Column
    private Long transactionHeaderId;

    @Column
    private Long coElementId;

    private Long segmentId;

    private Long segmentValueId;

    private String segmentValueName;
    private String type;

    public static CoElementDetail of(Long cid, String uid, CoElementDetailDTO request){
        return CoElementDetail.builder()
                .companyId(cid)
                .createBy(uid)
                .updateBy(uid)
                .transactionItemId(request.getTransactionItemId())
                .transactionHeaderId(request.getTransactionHeaderId())
                .coElementId(request.getId())
                .segmentId(request.getSegmentId())
                .segmentValueId(request.getSegmentValueId())
                .segmentValueName(request.getSegmentValueName())
                .status(request.getStatus())
                .build();
    }

    public static CoElementDetailDTO toDTO(CoElementDetail request) {
        return CoElementDetailDTO.builder()
                .id(request.getId())
                .transactionItemId(request.getTransactionItemId())
                .transactionHeaderId(request.getTransactionHeaderId())
                .coElementId(request.getCoElementId())
                .segmentId(request.getSegmentId())
                .segmentValueId(request.getSegmentValueId())
                .segmentValueName(request.getSegmentValueName())
                .status(request.getStatus())
                .companyId(request.getCompanyId())
                .build();
    }

    public static GlTransDetailsSegmentDTO toDTOTrans(CoElementDetail request) {
        return GlTransDetailsSegmentDTO.builder()
                .id(request.getId())
                .segmentId(request.getSegmentId())
                .segmentValueId(request.getSegmentValueId())
                .segmentValueName(request.getSegmentValueName())
                .status(request.getStatus())
                .companyId(request.getCompanyId())
                .build();
    }

    public static CoElementDetailDTO toDTOFromGlTransDetailsSegment(Long cid, String uid, GlTransDetailsSegmentDTO request) {
        return CoElementDetailDTO.builder()
                .segmentId(request.getSegmentId())
                .segmentValueId(request.getSegmentValueId())
                .segmentValueName(request.getSegmentValueName())
                .transactionItemId(request.getTransDetailId())
                .transactionHeaderId(request.getGlTransHeaderId())

                .createBy(request.getCreateBy())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .createDate(request.getCreateDate())
                .id(request.getId())
                .status(request.getStatus())

                .build();
    }
}

package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.dto.AssetDeprHeaderDTO;
import com.xdp.erp.accounting.share.dto.XDPBasePersistModel;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import com.xdp.lib.annotation.IdSnowflake;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import org.springframework.data.annotation.LastModifiedDate;

import java.time.Instant;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class AssetDeprHeader extends XDPBasePersistModel<Long> {

    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;
    @LastModifiedDate
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant docDate;
    @LastModifiedDate
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant postingDate;
    @Column
    private String documentNumber;
    @Column
    private Long periodId;
    @Column
    private Long fiscalYearId;
    @Column
    private String description;
    @Column
    private Integer deprType;
    @Column
    private Integer method;
    @Column
    private Long sobId;
    @Column
    private Long documentTypeId;
    @Column
    private String printFormatNumber;
    @Column
    private Long cancelId;
    @Column
    private Integer cancelStatus;

    public static AssetDeprHeader of(Long cid, String uid, AssetDeprHeaderDTO request){
        return AssetDeprHeader.builder()

                .docDate(request.getDocDate())
                .postingDate(request.getPostingDate())
                .documentNumber(request.getDocumentNumber())
                .periodId(request.getPeriodId())
                .fiscalYearId(request.getFiscalYearId())
                .description(request.getDescription())
                .deprType(request.getDeprType())
                .method(request.getMethod())
                .sobId(request.getSobId())
                .documentTypeId(request.getDocumentTypeId())
                .printFormatNumber(request.getPrintFormatNumber())
                .cancelId(request.getCancelId())
                .cancelStatus(request.getCancelStatus())
                .build();

    }

    public static AssetDeprHeaderDTO toDTO(AssetDeprHeader request){
        return AssetDeprHeaderDTO.builder()

                .id(request.getId())
                .status(request.getStatus())
                .createBy(request.getCreateBy())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .createDate(request.getCreateDate())

                .docDate(request.getDocDate())
                .postingDate(request.getPostingDate())
                .documentNumber(request.getDocumentNumber())
                .periodId(request.getPeriodId())
                .fiscalYearId(request.getFiscalYearId())
                .description(request.getDescription())
                .deprType(request.getDeprType())
                .method(request.getMethod())
                .sobId(request.getSobId())
                .documentTypeId(request.getDocumentTypeId())
                .printFormatNumber(request.getPrintFormatNumber())
                .cancelId(request.getCancelId())
                .cancelStatus(request.getCancelStatus())
                .build();
    }

    public AssetDeprHeaderDTO toDTO(){
        return toDTO(this);
    }

}

package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.dto.AssetDeprHeaderDTO;
import com.xdp.erp.accounting.request.CreateAssetDeprHeader;
import com.xdp.erp.md.share.base.XDPBasePersistModel;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.GenericGenerator;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.Id;
import java.util.Date;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class AssetDeprHeader extends XDPBasePersistModel<Long> {

    @Id
    @GenericGenerator(name = "id",strategy = "com.xdp.lib.generator.SnowflakeId")
    @GeneratedValue(generator = "id")
    private Long id;
    @Column
    private Date docDate;
    @Column
    private Date postingDate;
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

    public static AssetDeprHeader of(Long cid, String uid, CreateAssetDeprHeader request){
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
                .build();
    }

    public AssetDeprHeaderDTO toDTO(){
        return toDTO(this);
    }

    public static AssetDeprHeaderDTO toDTOFromAssetDeprTransHeader(Long cid, String uid, CreateAssetDeprHeader request){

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
                .description(request.getDescription())
                .deprType(request.getDeprType())
                .method(request.getMethod())
                .sobId(request.getSobId())
                .documentTypeId(request.getDocumentTypeId())
                .build();
    }
}

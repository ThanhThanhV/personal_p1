package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.dto.AssetDeprDetailDTO;
import com.xdp.erp.accounting.dto.SaveViewFilterDTO;
import com.xdp.erp.md.share.base.XDPBasePersistModel;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.GenericGenerator;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class SaveViewFilter extends XDPBasePersistModel<Long> {
    @Id
    @GenericGenerator(name = "id",strategy = "com.xdp.lib.generator.SnowflakeId")
    @GeneratedValue(generator = "id")
    private Long id;

    @Column(columnDefinition = "TEXT")
    private String jsonFilter;

    @Column
    private Integer screenType;

    @Column
    private Long moduleId;
    @Column
    private String nameSaveView;
    @Column
    private Boolean isDefault;

    public static SaveViewFilter of(Long cid, String uid, SaveViewFilterDTO request){
        return SaveViewFilter.builder()
                .companyId(cid)
                .createBy(uid)
                .updateBy(uid)
                .nameSaveView(request.getNameSaveView())
                .jsonFilter(request.getJsonFilter())
                .screenType(request.getScreenType())
                .moduleId(request.getModuleId())
                .isDefault(request.getIsDefault())
                .build();

    }

    public static SaveViewFilterDTO toDTO(SaveViewFilter request){

        return SaveViewFilterDTO.builder()
                .id(request.getId())
                .status(request.getStatus())
                .createBy(request.getCreateBy())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .createDate(request.getCreateDate())

                .nameSaveView(request.getNameSaveView())
                .jsonFilter(request.getJsonFilter())
                .screenType(request.getScreenType())
                .moduleId(request.getModuleId())
                .isDefault(request.getIsDefault())
                .build();
    }

    public SaveViewFilterDTO toDTO(){
        return toDTO(this);
    }

}

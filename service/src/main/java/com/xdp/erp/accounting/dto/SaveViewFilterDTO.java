package com.xdp.erp.accounting.dto;

import com.xdp.erp.md.share.base.XDPBaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class SaveViewFilterDTO extends XDPBaseDTO {
    private Long id;
    private String jsonFilter;
    private Integer screenType;
    private Long moduleId;
    private String nameSaveView;
    private Boolean isDefault;
}

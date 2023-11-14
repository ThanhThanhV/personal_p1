package com.xdp.erp.accounting.dto;

import com.xdp.erp.md.share.base.XDPBaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

@Data
@SuperBuilder
@NoArgsConstructor
public class AssetDeprHeaderDTO extends XDPBaseDTO {
    private Long id;
    private Date docDate;
    private Date postingDate;
    private String documentNumber;
    private Long periodId;
    private Long fiscalYearId;
    private String description;
    private Integer deprType;
    private Integer method;
    private Long sobId;
    private Long documentTypeId;
    private BigDecimal deprAmount;

    private List<AssetDeprDetailDTO> items;

    public AssetDeprHeaderDTO(XDPBaseDTOBuilder<?, ?> b, Long id, Date docDate, Date postingDate, String documentNumber, Long periodId, Long fiscalYearId, String description, Integer deprType, Integer method, Long sobId, Long documentTypeId) {
        super(b);
        this.id = id;
        this.docDate = docDate;
        this.postingDate = postingDate;
        this.documentNumber = documentNumber;
        this.periodId = periodId;
        this.fiscalYearId = fiscalYearId;
        this.description = description;
        this.deprType = deprType;
        this.method = method;
        this.sobId = sobId;
        this.documentTypeId = documentTypeId;
    }
}

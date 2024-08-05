package com.xdp.erp.accounting.dto;

import com.xdp.erp.accounting.request.CreateFaTransHeader;
import com.xdp.erp.md.share.base.XDPBaseDTO;
import com.xdp.erp.md.share.dto.AssetDTO;
import com.xdp.erp.md.share.utils.Constants;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import jakarta.persistence.Column;
import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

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
    private String printFormatNumber;
    private Long cancelId;
    private Integer cancelStatus;

    private List<AssetDeprDetailDTO> items;

    @Builder.Default
    private Map<String,Object> total = new HashMap<>();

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

    public static AssetDeprHeaderDTO fromCreateFaTransHeader(CreateFaTransHeader faTransHeader, Long fiscalYearId, AssetDTO asset) {
        List<AssetDeprDetailDTO> assetDeprDetailDTOs = new ArrayList<>();
        AssetDeprDetailDTO assetDeprDetailDTO = new AssetDeprDetailDTO();
        assetDeprDetailDTO.setAssetId(asset.getId());
        if (faTransHeader.getItems().size() > 0) {
            var item = faTransHeader.getItems().get(0);
            assetDeprDetailDTO.setDeprAmount(item.getLocalAmount().multiply(!faTransHeader.getPositive() ? BigDecimal.valueOf(-1) : BigDecimal.valueOf(1)));
        }
        assetDeprDetailDTO.setSegmentValueId(asset.getSegment01() != null ? asset.getSegment01() :
                        asset.getSegment02() != null ? asset.getSegment02() :
                                asset.getSegment03() != null ? asset.getSegment03() :
                                        asset.getSegment04() != null ? asset.getSegment04() :
                                                asset.getSegment05() != null ? asset.getSegment05() :
                                                        asset.getSegment06() != null ? asset.getSegment06() :
                                                                asset.getSegment07() != null ? asset.getSegment07() :
                                                                        asset.getSegment08() != null ? asset.getSegment08() :
                                                                                asset.getSegment09() != null ? asset.getSegment09() :
                                                                                        asset.getSegment10() != null ? asset.getSegment10() : null);
        assetDeprDetailDTOs.add(assetDeprDetailDTO);
        return AssetDeprHeaderDTO.builder()

                .docDate(faTransHeader.getDocDate())
                .postingDate(faTransHeader.getPostingDate())
                .periodId(faTransHeader.getPeriodId())
                .fiscalYearId(fiscalYearId)
                .description(faTransHeader.getDescription())
                .deprType(Constants.ASSET_TYPE.asset.v())

                .method(Constants.ASSET_DEPRECIATION_METHOD.list.v())
                .sobId(faTransHeader.getSobId())
                .documentTypeId(faTransHeader.getDocumentTypeId())
                .printFormatNumber(faTransHeader.getPrintFormatNumber())
                .items(assetDeprDetailDTOs)
                .build();
    }
}

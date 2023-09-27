package com.xdp.erp.accounting.request;

import com.xdp.erp.accounting.dto.AssetDeprDetailDTO;
import com.xdp.erp.accounting.dto.AssetDeprHeaderDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.util.List;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class CreateAssetDeprHeader extends AssetDeprHeaderDTO {

    private List<AssetDeprDetailDTO> items;

}

package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.dto.InventoryCommitteeDTO;
import com.xdp.erp.accounting.dto.InventoryDetailDTO;
import com.xdp.erp.md.share.base.XDPBasePersistModel;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.GenericGenerator;

import java.math.BigDecimal;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class InventoryDetails extends XDPBasePersistModel<Long>  {
    @Id
    @GenericGenerator(name = "id",strategy = "com.xdp.lib.generator.SnowflakeId")
    @GeneratedValue(generator = "id")
    private Long id;

    private Long assetId;
    //tu assetId
    // dien Ma tai san
    // dien bo phan su dung
    // so luong
    // organizationId;  bo phan su dung
    private Long assetAccountId;
    //Theo kiem ke
    private BigDecimal quantityInventory;
    private BigDecimal initialValueInventory;
    private BigDecimal currentValueInventory;
    //Chenh lech
    private BigDecimal quantityDifference;
    private BigDecimal initialValueDifference;
    private BigDecimal currentValueDifference;
    private String note;

    private Long organizationId;        //Bo phan su dung
    private Long companyCodeId;             //Don vi kinh doanh
    private Long managermentId;              //Bo phan quan ly
    private Long inventoryId;
    private String application;

    public static InventoryDetails of(Long cid, String uid, InventoryDetailDTO itemDto, Long inventoryId) {
        return InventoryDetails.builder()
                .id(itemDto.getId() == null ? null : itemDto.getId())
                .assetId(itemDto.getAssetId())
                .assetAccountId(itemDto.getAssetAccountId())
                .quantityInventory(itemDto.getQuantityInventory())
                .initialValueInventory(itemDto.getInitialValueInventory())
                .currentValueInventory(itemDto.getCurrentValueInventory())
                .quantityDifference(itemDto.getQuantityDifference())
                .initialValueDifference(itemDto.getInitialValueDifference())
                .currentValueDifference(itemDto.getCurrentValueDifference())
                .inventoryId(inventoryId)
                .createBy(uid)
                .updateBy(uid)
                .note(itemDto.getNote())
                .organizationId(itemDto.getOrganizationId())       //Bo phan su dung
                .companyCodeId(itemDto.getCompanyCodeId())            //Don vi kinh doanh
                .managermentId(itemDto.getManagermentId())
                .companyId(cid)
                .application(itemDto.getApplication())
                .build();
    }

    public InventoryDetailDTO toDTO() {
        InventoryDetailDTO dto = new InventoryDetailDTO();
        dto.setId(this.id);
        dto.setAssetId(this.assetId);
        dto.setAssetAccountId(this.assetAccountId);
        dto.setQuantityInventory(this.quantityInventory);
        dto.setInitialValueInventory(this.initialValueInventory);
        dto.setCurrentValueInventory(this.currentValueInventory);
        dto.setQuantityDifference(this.quantityDifference);
        dto.setInitialValueDifference(this.initialValueDifference);
        dto.setCurrentValueDifference(this.currentValueDifference);
        dto.setNote(this.note);
        dto.setOrganizationId(this.organizationId);
        dto.setCompanyCodeId(this.companyCodeId);
        dto.setManagermentId(this.managermentId);
        dto.setInventoryId(this.inventoryId);
        dto.setApplication(this.application);
        return dto;
    }
}

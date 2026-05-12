package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.dto.InventoryCommitteeDTO;
import com.xdp.erp.accounting.share.dto.XDPBasePersistModel;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import com.xdp.lib.annotation.IdSnowflake;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class InventoryCommittee extends XDPBasePersistModel<Long> {
    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;

    private String name;
    private String position;
    private String representative;
    private String role;
    private Long inventoryId;
    private String application;

    public static InventoryCommittee of(Long cid, String uid, InventoryCommitteeDTO itemDto, Long inventoryId) {
        return InventoryCommittee.builder()
                .id(itemDto.getId() == null ? null : itemDto.getId())
                .companyId(cid)
                .createBy(uid)
                .updateBy(uid)
                .name(itemDto.getName())
                .position(itemDto.getPosition())
                .representative(itemDto.getRepresentative())
                .role(itemDto.getRole())
                .inventoryId(inventoryId)
                .application(itemDto.getApplication())
                .build();
    }

    public InventoryCommitteeDTO toDTO() {
        InventoryCommitteeDTO dto = new InventoryCommitteeDTO();
        dto.setId(this.id);
        dto.setName(this.name);
        dto.setPosition(this.position);
        dto.setRepresentative(this.representative);
        dto.setRole(this.role);
        dto.setInventoryId(this.inventoryId);
        dto.setApplication(this.application);
        return dto;
    }
}

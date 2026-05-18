package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.dto.InventoryDTO;
import com.xdp.erp.accounting.share.dto.XDPBasePersistModel;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import com.xdp.lib.annotation.IdSnowflake;
import org.springframework.data.annotation.LastModifiedDate;

import java.time.Instant;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class Inventory extends XDPBasePersistModel<Long> {
    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;

    private String name;
    @LastModifiedDate
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant inventoryPeriod;
    private String application;

    public static Inventory of(Long cid, String uid, InventoryDTO itemDto) {
        return Inventory.builder()
                .id(cid == null ? null : itemDto.getId())
                .companyId(cid)
                .status(itemDto.getStatus() == null ? 1 : itemDto.getStatus())
                .createBy(uid)
                .updateBy(uid)
                .name(itemDto.getName())
                .inventoryPeriod(itemDto.getInventoryPeriod())
                .application(itemDto.getApplication())
                .build();
    }

    public static InventoryDTO mapDTO(Long cid, String uid, Inventory itemDto) {
        return InventoryDTO.builder()
                .id(cid == null ? null : itemDto.getId())
                .companyId(cid)
                .status(itemDto.getStatus() == null ? 1 : itemDto.getStatus())
                .createBy(uid)
                .updateBy(uid)
                .name(itemDto.getName())
                .inventoryPeriod(itemDto.getInventoryPeriod())
                .application(itemDto.getApplication())
                .build();
    }


}

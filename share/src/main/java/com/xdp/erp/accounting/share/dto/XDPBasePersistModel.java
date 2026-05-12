package com.xdp.erp.accounting.share.dto;

import com.xdp.lib.models.PersistableEntity;
import jakarta.persistence.MappedSuperclass;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

@Data
@NoArgsConstructor
@MappedSuperclass
@SuperBuilder
@EqualsAndHashCode(callSuper = false)
public abstract class XDPBasePersistModel<ID> extends PersistableEntity<ID>  {
}
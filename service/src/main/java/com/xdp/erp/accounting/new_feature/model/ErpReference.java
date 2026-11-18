package com.xdp.erp.accounting.new_feature.model;

import com.xdp.erp.accounting.share.dto.XDPBasePersistModel;
import com.xdp.lib.annotation.IdSnowflake;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "erp_reference")
@EqualsAndHashCode(callSuper = false)
public class ErpReference extends XDPBasePersistModel<Long> {
    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;
    // id goc
    private Long rootId;
    // id tham chieu
    private Long referenceId;
    // field string goc
    private String rootStrField;
    // field string tham chieu
    private String referenceStrField;
    // loai cot string ex: code, document number
    private String fieldType;
    // mo ta neu co
    private String description;
}

package com.xdp.erp.accounting.new_feature.model;

import com.xdp.erp.accounting.new_feature.dto.CommonErrorLogDTO;
import com.xdp.lib.annotation.IdSnowflake;
import com.xdp.lib.models.PersistableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

@Entity
@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class CommonErrorLog extends PersistableEntity<Long> {

    @Id
    @IdSnowflake
    private Long id;

    private String type;

    private Long referenceId;

    private String referenceCode;

    private String description;

    @Column(columnDefinition = "TEXT")
    private String errorMessage;

    @Column(columnDefinition = "TEXT")
    private String stackTrace;

    public static CommonErrorLogDTO toDTO(CommonErrorLog entity) {
        return CommonErrorLogDTO.builder()
                .id(entity.getId())
                .type(entity.getType())
                .referenceId(entity.getReferenceId())
                .referenceCode(entity.getReferenceCode())
                .description(entity.getDescription())
                .stackTrace(entity.getStackTrace())
                .errorMessage(entity.getErrorMessage())
                .createDate(entity.getCreateDate())
                .createBy(entity.getCreateBy())
                .build();
    }
}

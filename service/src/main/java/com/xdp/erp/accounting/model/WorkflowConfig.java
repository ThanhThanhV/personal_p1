package com.xdp.erp.accounting.model;

import com.xdp.lib.models.PersistableEntity;
import com.xdp.lib.utils.Constants;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.GenericGenerator;

import java.util.Date;

@EqualsAndHashCode(callSuper = false)
@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class WorkflowConfig extends PersistableEntity<Long> {
    @Id
    @GenericGenerator(name = "id", strategy = "com.xdp.lib.generator.SnowflakeId")
    @GeneratedValue(generator = "id")
    private Long id;
    private String name;
    private String workflowCategory;
    private String workflowCode;
    private String entity;
    private String entityType;

    public static WorkflowConfig of(Long cid, String uid, WorkflowConfig obj) {
        var builder = WorkflowConfig.builder();
        builder.companyId(cid);
        builder.createBy(uid);
        builder.updateBy(uid);
        builder.createDate(new Date());
        builder.modifiedDate(new Date());
        builder.status(Constants.ENTITY_ACTIVE);
        builder.workflowCategory(obj.getWorkflowCategory());
        builder.workflowCode(obj.getWorkflowCode());
        builder.name(obj.getName());
        builder.entity(obj.getEntity());
        builder.entityType(obj.getEntityType());
        return builder.build();
    }
}

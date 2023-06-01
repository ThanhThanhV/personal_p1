package com.xdp.erp.accounting.job.model;

import com.xdp.erp.md.share.base.XDPBasePersistModel;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.GenericGenerator;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.Id;
import java.util.Date;

//@Entity
//@Data
//@SuperBuilder
//@AllArgsConstructor
//@NoArgsConstructor
//@EqualsAndHashCode(callSuper = false)
//public class JobHistoryBackdateLog extends XDPBasePersistModel<Long> {
//    @Id
//    @GenericGenerator(name = "id",strategy = "com.xdp.lib.generator.SnowflakeId")
//    @GeneratedValue(generator = "id")
//    private Long id;
//    @Column
//    private Date timeStart;
//    @Column
//    private Date timeEnd;
//    @Column
//    private Boolean success = true;
//    @Column
//    private String exception;
//}

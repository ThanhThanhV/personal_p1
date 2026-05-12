package com.xdp.erp.accounting.share.base;

import jakarta.persistence.MappedSuperclass;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.io.Serializable;
import java.time.Instant;
import java.time.Instant;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@MappedSuperclass
public abstract class XDPBaseDTO implements Serializable  {
    public Long companyId;
    private Instant createDate;
    private Instant modifiedDate;
    private Integer status;
    private String createBy;
    private String updateBy;
}

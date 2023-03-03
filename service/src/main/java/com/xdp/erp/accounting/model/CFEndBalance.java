package com.xdp.erp.accounting.model;



import com.xdp.erp.accounting.dto.UpdateAccountHistoryDTO;
import com.xdp.erp.md.share.base.XDPBasePersistModel;
import com.xdp.erp.md.share.dto.CarryForwardDTO;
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
import java.math.BigDecimal;
import java.util.Date;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class CFEndBalance extends XDPBasePersistModel<Long> {
    @Id
    @GenericGenerator(name = "id",strategy = "com.xdp.lib.generator.SnowflakeId")
    @GeneratedValue(generator = "id")
    private Long id;
    @Column
    private Long accountId;
    @Column
    private BigDecimal endBalance;
    @Column
    private Long carryForwardId;

    public static CFEndBalance of(Long cid, String uid, UpdateAccountHistoryDTO request){
        return CFEndBalance.builder()
                .companyId(cid)
                .createBy(uid)
                .updateBy(uid)
                .accountId(request.getId())
                .endBalance(request.getEndBalance())
                .build();
    }
}



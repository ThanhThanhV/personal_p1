package com.xdp.erp.accounting.integrationBIDV.model;

import com.xdp.erp.md.share.base.XDPBasePersistModel;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.GenericGenerator;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "Log_Bank_Trans")
public class LogBankTrans extends XDPBasePersistModel<Long> {
    @Id
    @GenericGenerator(name = "id", strategy = "com.xdp.lib.generator.SnowflakeId")
    @GeneratedValue(generator = "id")
    private Long id;
    private String transId;
    private String transDate;
    private String serviceId;
    private String customerId;
    private String billId;
    private Long amount;
}

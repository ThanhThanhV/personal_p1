package com.xdp.erp.accounting.request.prePayment;

import com.xdp.erp.md.share.base.XDPBasePersistModel;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.GenericGenerator;

import javax.persistence.*;

@Data
@Builder
public class PrePaymentAlloRequest{
    
    private Long prepaymentSettingId;
    
    private Long segment1ObjectId;
    
    private Long segment2ObjectId;
    
    private Long segment3ObjectId;
    
    private Long segment4ObjectId;
    
    private Long segment5ObjectId;
    
    private Long segment6ObjectId;
    
    private Long segment7ObjectId;
    
    private Long segment8ObjectId;
    
    private Long segment9ObjectId;
    
    private Long segment10ObjectId;
    
    
}

